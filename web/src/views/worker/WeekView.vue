<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { Ban, Check, ChevronLeft, ChevronRight, Clock, WifiOff } from 'lucide-vue-next'
import ErrorState from '@/components/common/ErrorState.vue'
import type { BoardDto } from '@/api/types'
import { meApi } from '@/api/me'
import { addDays, longDate, timeLima, todayLima, weekRange, weekStartOf } from '@/lib/dates'

const weekStart = ref(weekStartOf())
const board = ref<BoardDto | null>(null)
const fromCache = ref(false)
const loading = ref(false)
const error = ref<string | null>(null)
const today = todayLima()
let seq = 0

const total = computed(() => board.value?.days.reduce((n, d) => n + d.assignments.length, 0) ?? 0)
const absentDates = computed(() => new Set(board.value?.absences.map((a) => a.date) ?? []))

async function load(ws = weekStart.value) {
  weekStart.value = ws
  const mine = ++seq
  loading.value = true
  error.value = null
  try {
    // Sin parámetro para la semana actual: así coincide con lo que guarda el service worker.
    const res = await meApi.week(ws === weekStartOf() ? undefined : ws)
    if (mine !== seq) return
    board.value = res.board
    fromCache.value = res.fromCache
  } catch (e) {
    if (mine === seq) error.value = (e as { message?: string }).message ?? 'Error'
  } finally {
    if (mine === seq) loading.value = false
  }
}

function onVisible() {
  if (document.visibilityState === 'visible') load()
}
onMounted(() => {
  load()
  document.addEventListener('visibilitychange', onVisible)
})
onBeforeUnmount(() => document.removeEventListener('visibilitychange', onVisible))
</script>

<template>
  <div class="px-4 pt-5 pt-safe">
    <header class="mb-4">
      <h1 class="text-2xl font-bold">Mi semana</h1>
      <div class="mt-2 flex items-center justify-between">
        <button class="flex size-12 items-center justify-center rounded-xl border border-slate-300 bg-white" aria-label="Semana anterior" @click="load(addDays(weekStart, -7))">
          <ChevronLeft class="size-6" />
        </button>
        <p class="font-semibold">{{ weekRange(weekStart) }}</p>
        <button class="flex size-12 items-center justify-center rounded-xl border border-slate-300 bg-white" aria-label="Semana siguiente" @click="load(addDays(weekStart, 7))">
          <ChevronRight class="size-6" />
        </button>
      </div>
    </header>

    <div v-if="fromCache" class="mb-4 flex items-center gap-2 rounded-xl bg-amber-100 px-4 py-3 text-amber-900" role="status">
      <WifiOff class="size-5 shrink-0" aria-hidden="true" />
      Sin conexión, mostrando datos guardados
    </div>

    <div v-if="!board && loading" class="space-y-3" aria-busy="true">
      <div v-for="i in 5" :key="i" class="skeleton h-20" />
    </div>
    <ErrorState v-else-if="!board && error" @retry="load()" />

    <ol v-else-if="board" class="space-y-3" :class="loading && 'opacity-60'">
      <li
        v-for="d in board.days"
        :key="d.date"
        class="rounded-2xl border-2 bg-white p-4"
        :class="d.date === today ? 'border-brand-600' : 'border-slate-200'"
        :aria-current="d.date === today ? 'date' : undefined"
      >
        <div class="flex items-center justify-between gap-2">
          <h2 class="font-bold" :class="d.date === today && 'text-brand-700'">{{ longDate(d.date) }}</h2>
          <span v-if="d.date === today" class="rounded-full bg-brand-600 px-2.5 py-0.5 text-sm font-semibold text-white">Hoy</span>
        </div>
        <p v-if="absentDates.has(d.date)" class="mt-1 font-medium text-amber-700">Día libre / ausencia</p>
        <p v-else-if="!d.assignments.length" class="mt-1 text-slate-500">Sin zonas</p>
        <ul v-else class="mt-2 space-y-1.5">
          <li v-for="a in d.assignments" :key="a.id" class="flex items-center gap-2">
            <Check v-if="a.status === 'DONE'" class="size-5 shrink-0 text-emerald-600" aria-label="Hecho" />
            <Ban v-else-if="a.status === 'SKIPPED'" class="size-5 shrink-0 text-slate-400" aria-label="No se hizo" />
            <Clock v-else class="size-5 shrink-0 text-slate-400" aria-label="Pendiente" />
            <span :class="a.status !== 'PENDING' && 'text-slate-500'">{{ a.zone.name }}</span>
            <span v-if="a.status === 'DONE' && a.doneAt" class="text-sm text-slate-400">· {{ timeLima(a.doneAt) }}</span>
          </li>
        </ul>
      </li>
    </ol>
    <p v-if="board && total === 0 && absentDates.size === 0" class="mt-4 text-center text-slate-500">Esta semana todavía no tienes zonas.</p>
  </div>
</template>
