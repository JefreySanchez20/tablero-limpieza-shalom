import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { AssignmentDto, WorkerAssignmentPatch } from '@/api/types'
import { meApi } from '@/api/me'
import { todayLima } from '@/lib/dates'

/** Tareas de hoy del trabajador (compartidas entre "Hoy" y el detalle). */
export const useTodayStore = defineStore('today', () => {
  const items = ref<AssignmentDto[]>([])
  const date = ref<string | null>(null)
  const loading = ref(false)
  const loaded = ref(false)
  const error = ref<string | null>(null)
  const fromCache = ref(false)
  const busyIds = ref<Set<number>>(new Set())

  const doneCount = computed(() => items.value.filter((a) => a.status === 'DONE').length)

  async function load() {
    loading.value = true
    error.value = null
    try {
      const res = await meApi.today()
      items.value = res.items
      fromCache.value = res.fromCache
      date.value = todayLima()
      loaded.value = true
    } catch (e) {
      error.value = (e as { message?: string }).message ?? 'Error'
    } finally {
      loading.value = false
    }
  }

  async function patch(id: number, body: WorkerAssignmentPatch) {
    busyIds.value.add(id)
    try {
      const updated = await meApi.patch(id, body)
      replace(updated)
      return updated
    } finally {
      busyIds.value.delete(id)
    }
  }

  /** Marca/desmarca un ítem del checklist al instante; si falla, vuelve atrás. */
  async function toggleChecklist(id: number, itemId: number) {
    const a = items.value.find((x) => x.id === id)
    if (!a) return
    const before = a.checklist.map((c) => ({ ...c }))
    a.checklist = a.checklist.map((c) => (c.id === itemId ? { ...c, done: !c.done } : c))
    try {
      const updated = await meApi.patch(id, { checklistDone: a.checklist.filter((c) => c.done).map((c) => c.id) })
      replace(updated)
    } catch (e) {
      a.checklist = before
      throw e
    }
  }

  async function uploadPhoto(id: number, file: Blob, filename: string, onProgress?: (pct: number) => void) {
    const updated = await meApi.uploadPhoto(id, file, filename, onProgress)
    replace(updated)
    return updated
  }

  function replace(a: AssignmentDto) {
    const i = items.value.findIndex((x) => x.id === a.id)
    if (i >= 0) items.value[i] = a
  }

  function reset() {
    items.value = []
    loaded.value = false
    date.value = null
  }

  return { items, date, loading, loaded, error, fromCache, busyIds, doneCount, load, patch, toggleChecklist, uploadPhoto, reset }
})
