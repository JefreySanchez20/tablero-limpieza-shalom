<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ChartNoAxesColumn } from 'lucide-vue-next'
import WeekNavigator from '@/components/admin/WeekNavigator.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ErrorState from '@/components/common/ErrorState.vue'
import type { StatsRow, UserDto } from '@/api/types'
import { adminApi } from '@/api/admin'
import { weekStartOf } from '@/lib/dates'

const weekStart = ref(weekStartOf())
const rows = ref<StatsRow[]>([])
const colors = ref(new Map<number, string>())
const loading = ref(true)
const error = ref<string | null>(null)
let seq = 0

async function load(ws = weekStart.value) {
  weekStart.value = ws
  const mine = ++seq
  loading.value = true
  error.value = null
  try {
    const [r, w] = await Promise.all([adminApi.stats(ws), adminApi.workers()])
    if (mine !== seq) return
    rows.value = r
    colors.value = new Map(w.map((x: UserDto) => [x.id, x.color]))
  } catch (e) {
    if (mine === seq) error.value = (e as { message?: string }).message ?? 'Error'
  } finally {
    if (mine === seq) loading.value = false
  }
}
onMounted(() => load())
</script>

<template>
  <div class="mx-auto w-full max-w-3xl px-4 py-4">
    <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
      <h1 class="text-xl font-bold">Resumen</h1>
      <WeekNavigator :week-start="weekStart" @change="load" />
    </div>
    <p class="mb-4 text-sm text-slate-500">El % cuenta solo lo que ya tocaba hacer: las zonas de días que todavía no llegan no lo bajan.</p>

    <div v-if="loading && !rows.length" class="space-y-2" aria-busy="true">
      <div v-for="i in 4" :key="i" class="skeleton h-20" />
    </div>
    <ErrorState v-else-if="error" :message="error" @retry="load()" />
    <EmptyState v-else-if="!rows.length" :icon="ChartNoAxesColumn" title="No hay trabajadores activos" />
    <ul v-else class="space-y-3" :class="loading && 'opacity-60'">
      <li v-for="r in rows" :key="r.workerId" class="rounded-2xl border border-slate-200 bg-white p-4">
        <div class="flex items-center justify-between gap-3">
          <p class="flex items-center gap-2 font-semibold">
            <span class="size-3 rounded-full" :style="{ background: colors.get(r.workerId) ?? '#94A3B8' }" aria-hidden="true" />
            {{ r.fullName }}
          </p>
          <p class="text-lg font-bold tabular-nums">{{ r.pct == null ? '—' : `${r.pct}%` }}</p>
        </div>
        <div
          class="mt-2 h-2.5 overflow-hidden rounded-full bg-slate-200"
          role="progressbar"
          :aria-label="`Cumplido por ${r.fullName}`"
          :aria-valuenow="r.pct ?? 0"
          aria-valuemin="0"
          aria-valuemax="100"
        >
          <div class="h-full rounded-full bg-brand-600 transition-all" :style="{ width: `${r.pct ?? 0}%` }" />
        </div>
        <p class="mt-2 text-sm text-slate-600">
          {{ r.assigned }} {{ r.assigned === 1 ? 'zona' : 'zonas' }} ·
          {{ r.done }} hechas · {{ r.skipped }} no hechas · {{ r.pending }} pendientes
        </p>
      </li>
    </ul>
  </div>
</template>
