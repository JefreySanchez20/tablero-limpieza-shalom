import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { AssignmentDto, AssignmentPatch, BoardDto, UserDto, ZoneDto } from '@/api/types'
import { adminApi } from '@/api/admin'
import { weekStartOf } from '@/lib/dates'

/** Semana que está viendo el admin + listas de referencia (trabajadores y zonas activas). */
export const useBoardStore = defineStore('board', () => {
  const weekStart = ref(weekStartOf())
  const board = ref<BoardDto | null>(null)
  const workers = ref<UserDto[]>([])
  const zones = ref<ZoneDto[]>([])
  const loading = ref(false)
  const error = ref<string | null>(null)
  let requestSeq = 0

  const workerById = computed(() => new Map(workers.value.map((w) => [w.id, w])))

  async function load(ws = weekStart.value) {
    weekStart.value = ws
    const seq = ++requestSeq
    loading.value = true
    error.value = null
    try {
      const [b, w, z] = await Promise.all([adminApi.board(ws), adminApi.workers(), adminApi.zones()])
      if (seq !== requestSeq) return // llegó tarde: el admin ya cambió de semana
      board.value = b
      workers.value = w
      zones.value = z
    } catch (e) {
      if (seq === requestSeq) error.value = (e as { message?: string }).message ?? 'Error'
    } finally {
      if (seq === requestSeq) loading.value = false
    }
  }

  /** Recarga solo el tablero (por ejemplo, para revertir un drag fallido). */
  async function reloadBoard() {
    const seq = ++requestSeq
    try {
      const b = await adminApi.board(weekStart.value)
      if (seq === requestSeq) board.value = b
    } catch {
      /* toast del cliente */
    }
  }

  /** Reemplaza el tablero con uno que devolvió el backend (generar / duplicar). */
  function setBoard(b: BoardDto) {
    requestSeq++ // descarta cualquier carga anterior en vuelo
    board.value = b
  }

  function day(date: string) {
    return board.value?.days.find((d) => d.date === date)
  }

  /** Reemplaza (o mueve de día) una tarjeta en el estado local. */
  function upsert(a: AssignmentDto) {
    if (!board.value) return
    for (const d of board.value.days) {
      const i = d.assignments.findIndex((x) => x.id === a.id)
      if (i >= 0) d.assignments.splice(i, 1)
    }
    const target = day(a.date)
    if (target) {
      target.assignments.push(a)
      target.assignments.sort((x, y) => x.position - y.position)
    }
  }

  function removeLocal(id: number) {
    board.value?.days.forEach((d) => {
      d.assignments = d.assignments.filter((x) => x.id !== id)
    })
  }

  async function create(date: string, zoneId: number, workerId?: number | null) {
    const a = await adminApi.createAssignment({ date, zoneId, workerId: workerId ?? undefined })
    upsert(a)
    return a
  }

  async function patch(id: number, body: AssignmentPatch, opts: { reloadAfter?: boolean } = {}) {
    const a = await adminApi.patchAssignment(id, body)
    if (opts.reloadAfter) await reloadBoard()
    else upsert(a)
    return a
  }

  async function remove(id: number) {
    await adminApi.deleteAssignment(id)
    removeLocal(id)
  }

  return { weekStart, board, workers, zones, loading, error, workerById, load, reloadBoard, setBoard, day, create, patch, remove }
})
