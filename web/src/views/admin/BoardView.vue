<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import type { DraggableEvent } from 'vue-draggable-plus'
import { CalendarDays, Users } from 'lucide-vue-next'
import WeekNavigator from '@/components/admin/WeekNavigator.vue'
import BoardColumn from '@/components/admin/BoardColumn.vue'
import AssignmentSheet from '@/components/admin/AssignmentSheet.vue'
import AddZoneDialog from '@/components/admin/AddZoneDialog.vue'
import WeekActions from '@/components/admin/WeekActions.vue'
import WorkerChip from '@/components/admin/WorkerChip.vue'
import ErrorState from '@/components/common/ErrorState.vue'
import { useBoardStore } from '@/stores/board'
import { useUiStore } from '@/stores/ui'
import type { AssignmentDto, ZoneDto } from '@/api/types'
import { dayName, shortDay, todayLima } from '@/lib/dates'
import { getItem, setItem } from '@/lib/storage'

const store = useBoardStore()
const ui = useUiStore()

type Mode = 'day' | 'worker'
const mode = ref<Mode>((getItem('tl_board_mode') as Mode) || 'day')
watch(mode, (m) => setItem('tl_board_mode', m))

const scroller = ref<HTMLElement | null>(null)
const today = todayLima()

// ---------- Carga ----------
async function changeWeek(ws: string) {
  await store.load(ws)
  pickDefaultDay()
  centerToday()
}

onMounted(async () => {
  await store.load()
  pickDefaultDay()
  centerToday()
})

async function centerToday() {
  await nextTick()
  const el = scroller.value?.querySelector<HTMLElement>(`[data-col="${mode.value === 'day' ? today : 'none'}"]`)
  if (el && scroller.value && window.innerWidth < 1024) {
    scroller.value.scrollLeft = el.offsetLeft - (scroller.value.clientWidth - el.clientWidth) / 2
  }
}

function dayProgress(list: AssignmentDto[]) {
  return `${list.filter((a) => a.status === 'DONE').length}/${list.length} hechas`
}

function absentOn(date: string) {
  return store.board?.absences.filter((x) => x.date === date) ?? []
}

// ---------- Vista "Por trabajador" (un día a la vez) ----------
const selectedDay = ref(today)
function pickDefaultDay() {
  const days = store.board?.days.map((d) => d.date) ?? []
  selectedDay.value = days.includes(today) ? today : (days[0] ?? today)
}

interface WorkerCol { key: string; title: string; color?: string; workerId: number | null; items: AssignmentDto[] }
const workerCols = ref<WorkerCol[]>([])

function buildWorkerCols() {
  const list = store.day(selectedDay.value)?.assignments ?? []
  const cols: WorkerCol[] = store.workers.map((w) => ({ key: `w${w.id}`, title: w.fullName, color: w.color, workerId: w.id, items: [] }))
  const none: WorkerCol = { key: 'none', title: 'Sin asignar', workerId: null, items: [] }
  for (const a of list) {
    if (!a.worker) { none.items.push(a); continue }
    let col = cols.find((c) => c.workerId === a.worker!.id)
    if (!col) {
      col = { key: `w${a.worker.id}`, title: `${a.worker.fullName} (inactivo)`, color: a.worker.color, workerId: a.worker.id, items: [] }
      cols.push(col)
    }
    col.items.push(a)
  }
  workerCols.value = [none, ...cols]
}
watch(() => [store.board, store.workers, selectedDay.value], buildWorkerCols, { deep: true, immediate: true })

// ---------- Drag & drop ----------
async function onDayDrop(evt: DraggableEvent) {
  const id = Number((evt.item as HTMLElement).dataset.id)
  const from = (evt.from as HTMLElement).dataset.col
  const to = (evt.to as HTMLElement).dataset.col
  if (!id || !to || (from === to && evt.oldIndex === evt.newIndex)) return
  try {
    await store.patch(id, from === to ? { position: evt.newIndex } : { date: to, position: evt.newIndex }, { reloadAfter: true })
  } catch {
    await store.reloadBoard() // revertir
  }
}

async function onWorkerDrop(evt: DraggableEvent) {
  const id = Number((evt.item as HTMLElement).dataset.id)
  const from = (evt.from as HTMLElement).dataset.col
  const to = (evt.to as HTMLElement).dataset.col
  if (!id || !to || from === to) return
  const col = workerCols.value.find((c) => c.key === to)
  if (!col) return
  try {
    await store.patch(id, col.workerId == null ? { clearWorker: true } : { workerId: col.workerId })
  } catch {
    buildWorkerCols() // revertir
  }
}

// ---------- Hoja de la tarjeta ----------
const selected = ref<AssignmentDto | null>(null)

// ---------- Agregar zona ----------
const addFor = ref<{ date: string; workerId: number | null; workerName?: string } | null>(null)
const takenZoneIds = computed(() => (addFor.value ? (store.day(addFor.value.date)?.assignments.map((a) => a.zone.id) ?? []) : []))

async function addZone(zone: ZoneDto) {
  if (!addFor.value) return
  const { date, workerId } = addFor.value
  try {
    await store.create(date, zone.id, workerId)
    ui.toast(`${zone.name} agregada`, 'success')
    addFor.value = null
  } catch {
    /* toast del cliente */
  }
}
</script>

<template>
  <div class="flex min-h-0 flex-1 flex-col">
    <div class="flex flex-wrap items-center justify-between gap-3 px-4 py-3">
      <WeekNavigator :week-start="store.weekStart" @change="changeWeek" />
      <div class="inline-flex rounded-xl border border-slate-300 p-0.5" role="tablist" aria-label="Vista del tablero">
        <button
          role="tab"
          :aria-selected="mode === 'day'"
          class="flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium"
          :class="mode === 'day' ? 'bg-brand-600 text-white' : 'text-slate-600'"
          @click="mode = 'day'; centerToday()"
        >
          <CalendarDays class="size-4" aria-hidden="true" /> Por día
        </button>
        <button
          role="tab"
          :aria-selected="mode === 'worker'"
          class="flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium"
          :class="mode === 'worker' ? 'bg-brand-600 text-white' : 'text-slate-600'"
          @click="mode = 'worker'"
        >
          <Users class="size-4" aria-hidden="true" /> Por trabajador
        </button>
      </div>
    </div>

    <WeekActions />

    <!-- Selector de día en la vista por trabajador -->
    <div v-if="mode === 'worker' && store.board" class="flex gap-1.5 overflow-x-auto px-4 pb-3">
      <button
        v-for="d in store.board.days"
        :key="d.date"
        class="shrink-0 rounded-full border px-3 py-1.5 text-sm font-medium"
        :class="d.date === selectedDay ? 'border-brand-600 bg-brand-600 text-white' : 'border-slate-300 text-slate-700'"
        :aria-pressed="d.date === selectedDay"
        @click="selectedDay = d.date"
      >
        {{ shortDay(d.date) }}
      </button>
    </div>

    <ErrorState v-if="store.error && !store.board" :message="store.error" @retry="store.load()" />

    <div v-else-if="!store.board" class="flex gap-3 overflow-hidden px-4 lg:grid lg:grid-cols-7" aria-busy="true">
      <div v-for="i in 7" :key="i" class="skeleton h-72 w-[85vw] shrink-0 lg:w-auto" />
    </div>

    <div
      v-else
      ref="scroller"
      class="flex flex-1 snap-x snap-mandatory gap-3 overflow-x-auto px-4 pb-6 lg:overflow-x-auto"
      :class="[mode === 'day' && 'lg:grid lg:grid-cols-7 lg:overflow-visible', store.loading && 'opacity-60']"
    >
      <template v-if="mode === 'day'">
        <BoardColumn
          v-for="d in store.board.days"
          :key="d.date"
          v-model="d.assignments"
          :col-key="d.date"
          :title="`${dayName(d.date)} ${Number(d.date.slice(8))}`"
          :subtitle="d.assignments.length ? dayProgress(d.assignments) : 'Sin zonas'"
          :highlight="d.date === today"
          @open="selected = $event"
          @add="addFor = { date: d.date, workerId: null }"
          @end="onDayDrop"
        >
          <template #header>
            <div v-if="absentOn(d.date).length" class="mt-1 flex flex-wrap gap-1">
              <span v-for="ab in absentOn(d.date)" :key="ab.id" class="rounded-full bg-amber-100 px-2 py-0.5 text-xs text-amber-900">
                Falta: {{ ab.workerName.split(' ')[0] }}
              </span>
            </div>
          </template>
        </BoardColumn>
      </template>
      <template v-else>
        <BoardColumn
          v-for="c in workerCols"
          :key="c.key"
          v-model="c.items"
          class="lg:w-72"
          :col-key="c.key"
          :title="c.title"
          :subtitle="`${c.items.length} ${c.items.length === 1 ? 'zona' : 'zonas'}`"
          :danger="c.workerId == null && c.items.length > 0"
          hide-worker
          :add-label="`Agregar zona a ${c.title}`"
          @open="selected = $event"
          @add="addFor = { date: selectedDay, workerId: c.workerId, workerName: c.workerId ? c.title : undefined }"
          @end="onWorkerDrop"
        >
          <template v-if="c.color" #header>
            <WorkerChip class="mt-1" :name="c.title.split(' ')[0]" :color="c.color" small />
          </template>
        </BoardColumn>
      </template>
    </div>

    <p v-if="store.board && !store.workers.length" class="px-4 pb-4 text-sm text-slate-500">
      Aún no tienes trabajadores. Créalos en la pestaña “Trabajadores”.
    </p>

    <AssignmentSheet :assignment="selected" @close="selected = null" />
    <AddZoneDialog
      :open="!!addFor"
      :date="addFor?.date ?? null"
      :zones="store.zones"
      :taken-zone-ids="takenZoneIds"
      :worker-name="addFor?.workerName"
      @close="addFor = null"
      @pick="addZone"
    />
  </div>
</template>
