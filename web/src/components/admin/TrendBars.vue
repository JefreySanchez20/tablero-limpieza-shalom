<script setup lang="ts">
/**
 * Columnas de % por semana (una sola serie, un solo color).
 * - size "lg": gráfico del equipo, con fechas abajo y el valor de la última semana sobre su columna.
 * - size "sm": minigráfico por trabajador; la semana actual en el color de la marca y las anteriores en gris.
 * Al pasar el mouse o con el teclado, cada columna muestra "Semana del 16 nov: 82 %".
 */
import { computed, ref } from 'vue'
import type { WeekPoint } from '@/api/types'
import { dayMonth } from '@/lib/dates'

const props = withDefaults(defineProps<{ points: WeekPoint[]; size?: 'sm' | 'lg'; label: string }>(), { size: 'lg' })

const active = ref<number | null>(null)
const lg = computed(() => props.size === 'lg')
const last = computed(() => props.points.length - 1)

function text(p: WeekPoint) {
  return `Semana del ${dayMonth(p.weekStart)}: ${p.pct == null ? 'sin tareas' : `${p.pct} %`}`
}
</script>

<template>
  <figure class="relative select-none" :aria-label="label">
    <div class="flex items-end" :class="lg ? 'h-28 gap-1.5 border-b border-slate-200' : 'h-7 gap-0.5'">
      <div
        v-for="(p, i) in points"
        :key="p.weekStart"
        class="relative flex h-full flex-1 cursor-default flex-col items-center justify-end outline-none"
        tabindex="0"
        :aria-label="text(p)"
        @pointerenter="active = i"
        @pointerleave="active = null"
        @focus="active = i"
        @blur="active = null"
      >
        <span
          v-if="lg && i === last && p.pct != null"
          class="mb-1 text-xs font-semibold text-slate-700"
        >{{ p.pct }}%</span>
        <div
          v-if="p.pct != null"
          class="rounded-t-[4px] transition-[filter] duration-150"
          :class="[
            lg ? 'w-full max-w-6' : 'w-full max-w-1.5',
            i === last || lg ? 'bg-brand-500' : 'bg-slate-300',
            active === i && 'brightness-110',
          ]"
          :style="{ height: `max(${p.pct}%, 2px)` }"
        />
        <div v-else-if="!lg" class="h-px w-full max-w-1.5 bg-slate-200" />
      </div>
    </div>
    <div v-if="lg" class="mt-1 flex gap-1.5">
      <span v-for="p in points" :key="p.weekStart" class="flex-1 text-center text-[10px] text-slate-500">{{ dayMonth(p.weekStart) }}</span>
    </div>
    <div
      v-if="active != null"
      role="tooltip"
      class="pointer-events-none absolute z-10 -translate-x-1/2 whitespace-nowrap rounded-lg bg-slate-900 px-2.5 py-1.5 text-xs text-white shadow-lg"
      :style="{ left: `${((active + 0.5) / points.length) * 100}%`, bottom: lg ? 'calc(100% - 0.5rem)' : 'calc(100% + 0.25rem)' }"
    >
      <strong class="font-semibold">{{ points[active].pct == null ? '—' : `${points[active].pct} %` }}</strong>
      <span class="ml-1 text-slate-300">semana del {{ dayMonth(points[active].weekStart) }}</span>
    </div>
  </figure>
</template>
