<script setup lang="ts">
import { ChevronLeft, ChevronRight } from 'lucide-vue-next'
import { addDays, weekRange, weekStartOf } from '@/lib/dates'

const props = defineProps<{ weekStart: string }>()
const emit = defineEmits<{ change: [weekStart: string] }>()
const isCurrent = () => props.weekStart === weekStartOf()
</script>

<template>
  <div class="flex items-center gap-1">
    <button class="rounded-lg p-2 hover:bg-slate-100" aria-label="Semana anterior" @click="emit('change', addDays(weekStart, -7))">
      <ChevronLeft class="size-5" />
    </button>
    <span class="min-w-28 text-center font-semibold">{{ weekRange(weekStart) }}</span>
    <button class="rounded-lg p-2 hover:bg-slate-100" aria-label="Semana siguiente" @click="emit('change', addDays(weekStart, 7))">
      <ChevronRight class="size-5" />
    </button>
    <button
      class="ml-1 rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-medium hover:bg-slate-50 disabled:opacity-40"
      :disabled="isCurrent()"
      @click="emit('change', weekStartOf())"
    >
      Hoy
    </button>
  </div>
</template>
