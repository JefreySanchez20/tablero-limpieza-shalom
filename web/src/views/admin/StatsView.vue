<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { CalendarOff, Camera, ChartNoAxesColumn, ChevronLeft, ChevronRight, CircleCheck, Ban } from 'lucide-vue-next'
import TrendBars from '@/components/admin/TrendBars.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ErrorState from '@/components/common/ErrorState.vue'
import type { Dashboard } from '@/api/types'
import { adminApi } from '@/api/admin'
import { addDays, addMonths, monthEndOf, monthLabel, monthStartOf, todayLima, weekRange, weekStartOf } from '@/lib/dates'

type Mode = 'week' | 'month'

const mode = ref<Mode>('week')
/** Lunes de la semana o día 1 del mes, según el modo. */
const anchor = ref(weekStartOf())
const data = ref<Dashboard | null>(null)
const loading = ref(true)
const error = ref<string | null>(null)
let seq = 0

const range = computed(() =>
  mode.value === 'week'
    ? { from: anchor.value, to: addDays(anchor.value, 6) }
    : { from: anchor.value, to: monthEndOf(anchor.value) },
)
const label = computed(() => (mode.value === 'week' ? weekRange(anchor.value) : monthLabel(anchor.value)))
const current = computed(() => anchor.value === (mode.value === 'week' ? weekStartOf() : monthStartOf()))

async function load() {
  const mine = ++seq
  loading.value = true
  error.value = null
  try {
    const d = await adminApi.dashboard(range.value.from, range.value.to)
    if (mine === seq) data.value = d
  } catch (e) {
    if (mine === seq) error.value = (e as { message?: string }).message ?? 'Error'
  } finally {
    if (mine === seq) loading.value = false
  }
}

function setMode(m: Mode) {
  if (m === mode.value) return
  const ref0 = mode.value === 'week' && anchor.value <= todayLima() && todayLima() <= addDays(anchor.value, 6) ? todayLima() : anchor.value
  mode.value = m
  anchor.value = m === 'week' ? weekStartOf(ref0) : monthStartOf(ref0)
  load()
}
function move(step: number) {
  anchor.value = mode.value === 'week' ? addDays(anchor.value, 7 * step) : addMonths(anchor.value, step)
  load()
}
function goToday() {
  anchor.value = mode.value === 'week' ? weekStartOf() : monthStartOf()
  load()
}
onMounted(load)

const pct = (v: number | null) => (v == null ? '—' : `${v}%`)
const plural = (n: number, one: string, many: string) => `${n} ${n === 1 ? one : many}`
</script>

<template>
  <div class="mx-auto w-full max-w-4xl px-4 py-4">
    <!-- Filtros: una sola fila arriba -->
    <div class="mb-2 flex flex-wrap items-center gap-3">
      <h1 class="mr-auto text-xl font-bold">Resumen</h1>
      <div class="flex rounded-xl border border-slate-300 p-0.5" role="group" aria-label="Periodo">
        <button
          v-for="m in (['week', 'month'] as const)"
          :key="m"
          class="press rounded-lg px-3 py-1.5 text-sm font-medium"
          :class="mode === m ? 'bg-brand-600 text-white' : 'text-slate-600 hover:bg-slate-100'"
          :aria-pressed="mode === m"
          @click="setMode(m)"
        >
          {{ m === 'week' ? 'Semana' : 'Mes' }}
        </button>
      </div>
      <div class="flex items-center gap-1">
        <button class="rounded-lg p-2 hover:bg-slate-100" :aria-label="mode === 'week' ? 'Semana anterior' : 'Mes anterior'" @click="move(-1)">
          <ChevronLeft class="size-5" />
        </button>
        <span class="min-w-32 text-center font-semibold">{{ label }}</span>
        <button class="rounded-lg p-2 hover:bg-slate-100" :aria-label="mode === 'week' ? 'Semana siguiente' : 'Mes siguiente'" @click="move(1)">
          <ChevronRight class="size-5" />
        </button>
        <button
          class="ml-1 rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-medium hover:bg-slate-50 disabled:opacity-40"
          :disabled="current"
          @click="goToday"
        >
          Hoy
        </button>
      </div>
    </div>
    <p class="mb-4 text-sm text-slate-500">El % cuenta solo lo que ya tocaba hacer: las zonas de días que todavía no llegan no lo bajan.</p>

    <div v-if="loading && !data" class="space-y-3" aria-busy="true">
      <div class="skeleton h-44" />
      <div class="grid grid-cols-2 gap-3 sm:grid-cols-4"><div v-for="i in 4" :key="i" class="skeleton h-20" /></div>
      <div v-for="i in 3" :key="i" class="skeleton h-24" />
    </div>
    <ErrorState v-else-if="error && !data" :message="error" @retry="load" />
    <EmptyState v-else-if="data && !data.workers.length" :icon="ChartNoAxesColumn" title="No hay trabajadores activos" />

    <div v-else-if="data" class="space-y-6 transition-opacity" :class="loading && 'opacity-60'">
      <!-- Cifra principal + tendencia del equipo -->
      <section class="grid gap-5 rounded-2xl border border-slate-200 bg-white p-5 md:grid-cols-[1fr_1.5fr] md:items-end">
        <div>
          <p class="text-sm font-medium text-slate-600">Cumplimiento del equipo</p>
          <p class="mt-1 text-5xl font-semibold tracking-tight">{{ pct(data.totals.pct) }}</p>
          <p class="mt-2 text-sm text-slate-600">
            {{ plural(data.totals.done, 'zona hecha', 'zonas hechas') }} de {{ data.totals.assigned }} asignadas
            <template v-if="data.totals.pending"> · {{ data.totals.pending }} pendientes</template>
          </p>
          <p v-if="data.totals.avgDoneTime" class="mt-1 text-sm text-slate-600">
            Terminan en promedio a las <strong class="font-semibold text-slate-800">{{ data.totals.avgDoneTime }}</strong>
          </p>
        </div>
        <div>
          <p class="mb-2 text-xs font-medium text-slate-500">Últimas 8 semanas</p>
          <TrendBars :points="data.teamTrend" label="Cumplimiento del equipo en las últimas 8 semanas" />
        </div>
      </section>

      <!-- Totales -->
      <section class="grid grid-cols-2 gap-3 sm:grid-cols-4" aria-label="Totales del periodo">
        <div class="rounded-2xl border border-slate-200 bg-white p-4">
          <p class="flex items-center gap-1.5 text-sm text-slate-600"><CircleCheck class="size-4 text-slate-400" aria-hidden="true" /> Hechas</p>
          <p class="mt-1 text-2xl font-semibold">{{ data.totals.done }}</p>
        </div>
        <div class="rounded-2xl border border-slate-200 bg-white p-4">
          <p class="flex items-center gap-1.5 text-sm text-slate-600"><Ban class="size-4 text-slate-400" aria-hidden="true" /> No se hizo</p>
          <p class="mt-1 text-2xl font-semibold">{{ data.totals.skipped }}</p>
        </div>
        <div class="rounded-2xl border border-slate-200 bg-white p-4">
          <p class="flex items-center gap-1.5 text-sm text-slate-600"><CalendarOff class="size-4 text-slate-400" aria-hidden="true" /> Faltas</p>
          <p class="mt-1 text-2xl font-semibold">{{ data.totals.absenceDays }} <span class="text-base font-normal text-slate-500">{{ data.totals.absenceDays === 1 ? 'día' : 'días' }}</span></p>
        </div>
        <div class="rounded-2xl border border-slate-200 bg-white p-4">
          <p class="flex items-center gap-1.5 text-sm text-slate-600"><Camera class="size-4 text-slate-400" aria-hidden="true" /> Con foto</p>
          <p class="mt-1 text-2xl font-semibold">{{ pct(data.totals.photoPct) }}</p>
        </div>
      </section>

      <!-- Por trabajador -->
      <section>
        <h2 class="mb-3 text-lg font-semibold">Por trabajador</h2>
        <ul class="space-y-3">
          <li v-for="w in data.workers" :key="w.workerId" class="flex gap-4 rounded-2xl border border-slate-200 bg-white p-4">
            <div class="min-w-0 flex-1">
              <div class="flex items-center justify-between gap-3">
                <p class="flex min-w-0 items-center gap-2 font-semibold">
                  <span class="size-3 shrink-0 rounded-full" :style="{ background: w.color }" aria-hidden="true" />
                  <span class="truncate">{{ w.fullName }}</span>
                </p>
                <p class="text-lg font-semibold">{{ pct(w.pct) }}</p>
              </div>
              <div
                class="mt-2 h-2.5 overflow-hidden rounded-full bg-brand-100"
                role="progressbar"
                :aria-label="`Cumplimiento de ${w.fullName}`"
                :aria-valuenow="w.pct ?? 0"
                aria-valuemin="0"
                aria-valuemax="100"
              >
                <div class="h-full rounded-full bg-brand-600 transition-[width] duration-500" :style="{ width: `${w.pct ?? 0}%` }" />
              </div>
              <p class="mt-2 text-sm text-slate-600">
                {{ plural(w.assigned, 'zona', 'zonas') }} · {{ w.done }} hechas · {{ w.skipped }} no se hizo · {{ w.pending }} pendientes
              </p>
              <div class="mt-2 flex flex-wrap gap-1.5 text-xs text-slate-600">
                <span v-if="w.avgDoneTime" class="rounded-full bg-slate-100 px-2 py-0.5">Termina ~{{ w.avgDoneTime }}</span>
                <span v-if="w.photoPct != null" class="rounded-full bg-slate-100 px-2 py-0.5">Con foto {{ w.photoPct }}%</span>
                <span v-if="w.absenceDays" class="rounded-full bg-slate-100 px-2 py-0.5">{{ plural(w.absenceDays, 'falta', 'faltas') }}</span>
              </div>
            </div>
            <div class="w-24 shrink-0 self-center">
              <TrendBars :points="w.trend" size="sm" :label="`Cumplimiento de ${w.fullName} en las últimas 8 semanas`" />
              <p class="mt-1 text-center text-[10px] text-slate-500">8 semanas</p>
            </div>
          </li>
        </ul>
      </section>

      <!-- Zonas que más quedan sin hacer -->
      <section>
        <h2 class="mb-1 text-lg font-semibold">Zonas que más quedan sin hacer</h2>
        <p class="mb-3 text-sm text-slate-500">Cuenta "No se hizo" y lo que quedó pendiente de días que ya pasaron.</p>
        <p v-if="!data.zones.length" class="rounded-2xl border border-slate-200 bg-white p-4 text-slate-600">
          Ninguna zona quedó sin hacer en este periodo.
        </p>
        <ul v-else class="space-y-3 rounded-2xl border border-slate-200 bg-white p-4">
          <li v-for="z in data.zones" :key="z.zoneId">
            <div class="flex items-baseline justify-between gap-3 text-sm">
              <span class="font-medium">{{ z.name }}</span>
              <span class="text-slate-500">{{ z.missed }} de {{ z.assigned }} veces</span>
            </div>
            <div class="mt-1 flex items-center gap-2">
              <div class="h-2 flex-1">
                <div class="h-full rounded-r-[4px] bg-brand-500" :style="{ width: `max(${z.missPct}%, 2px)` }" />
              </div>
              <span class="w-10 text-right text-sm font-semibold tabular-nums">{{ z.missPct }}%</span>
            </div>
          </li>
        </ul>
      </section>

      <!-- Vista de tabla -->
      <details class="rounded-2xl border border-slate-200 bg-white">
        <summary class="cursor-pointer px-4 py-3 text-sm font-medium text-slate-700">Ver como tabla</summary>
        <div class="overflow-x-auto px-4 pb-4">
          <table class="w-full min-w-[40rem] text-left text-sm">
            <thead class="text-slate-500">
              <tr>
                <th class="py-2 pr-3 font-medium">Trabajador</th>
                <th class="py-2 pr-3 text-right font-medium">Cumplimiento</th>
                <th class="py-2 pr-3 text-right font-medium">Hechas</th>
                <th class="py-2 pr-3 text-right font-medium">No se hizo</th>
                <th class="py-2 pr-3 text-right font-medium">Pendientes</th>
                <th class="py-2 pr-3 text-right font-medium">Con foto</th>
                <th class="py-2 pr-3 text-right font-medium">Hora prom.</th>
                <th class="py-2 text-right font-medium">Faltas</th>
              </tr>
            </thead>
            <tbody class="tabular-nums">
              <tr v-for="w in data.workers" :key="w.workerId" class="border-t border-slate-100">
                <td class="py-2 pr-3">{{ w.fullName }}</td>
                <td class="py-2 pr-3 text-right font-semibold">{{ pct(w.pct) }}</td>
                <td class="py-2 pr-3 text-right">{{ w.done }}</td>
                <td class="py-2 pr-3 text-right">{{ w.skipped }}</td>
                <td class="py-2 pr-3 text-right">{{ w.pending }}</td>
                <td class="py-2 pr-3 text-right">{{ pct(w.photoPct) }}</td>
                <td class="py-2 pr-3 text-right">{{ w.avgDoneTime ?? '—' }}</td>
                <td class="py-2 text-right">{{ w.absenceDays }}</td>
              </tr>
              <tr class="border-t-2 border-slate-200 font-semibold">
                <td class="py-2 pr-3">Equipo</td>
                <td class="py-2 pr-3 text-right">{{ pct(data.totals.pct) }}</td>
                <td class="py-2 pr-3 text-right">{{ data.totals.done }}</td>
                <td class="py-2 pr-3 text-right">{{ data.totals.skipped }}</td>
                <td class="py-2 pr-3 text-right">{{ data.totals.pending }}</td>
                <td class="py-2 pr-3 text-right">{{ pct(data.totals.photoPct) }}</td>
                <td class="py-2 pr-3 text-right">{{ data.totals.avgDoneTime ?? '—' }}</td>
                <td class="py-2 text-right">{{ data.totals.absenceDays }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </details>
    </div>
  </div>
</template>
