<script setup lang="ts">
import { computed } from 'vue'
import { Ban, Check, ListChecks, StickyNote } from 'lucide-vue-next'
import type { AssignmentDto } from '@/api/types'
import DifficultyDots from './DifficultyDots.vue'
import WorkerChip from './WorkerChip.vue'
import { shortDay } from '@/lib/dates'
import { thumbUrl } from '@/lib/photos'

const props = defineProps<{ a: AssignmentDto; showDate?: boolean; hideWorker?: boolean }>()
const emit = defineEmits<{ open: [] }>()

const firstName = computed(() => props.a.worker?.fullName.split(' ')[0] ?? '')
const checked = computed(() => props.a.checklist.filter((c) => c.done).length)
</script>

<template>
  <div
    :data-id="a.id"
    role="button"
    tabindex="0"
    class="min-w-0 cursor-grab touch-manipulation rounded-xl border bg-white p-3 shadow-sm select-none hover:border-slate-300 active:cursor-grabbing"
    :class="[
      !a.worker ? 'border-2 border-red-400' : 'border-slate-200',
      a.status === 'DONE' && 'bg-emerald-50',
      a.status === 'SKIPPED' && 'bg-slate-100 opacity-75',
    ]"
    :aria-label="`${a.zone.name}, ${a.worker ? a.worker.fullName : 'sin asignar'}`"
    @click="emit('open')"
    @keydown.enter.prevent="emit('open')"
    @keydown.space.prevent="emit('open')"
  >
    <div class="flex items-start justify-between gap-2">
      <p class="min-w-0 flex-1 font-semibold leading-tight [overflow-wrap:break-word]" :class="a.status === 'SKIPPED' && 'line-through'">{{ a.zone.name }}</p>
      <Check v-if="a.status === 'DONE'" class="size-5 shrink-0 text-emerald-600" aria-label="Hecho" />
      <Ban v-else-if="a.status === 'SKIPPED'" class="size-5 shrink-0 text-slate-500" aria-label="No se hizo" />
    </div>
    <p v-if="showDate" class="mt-0.5 text-xs text-slate-500">{{ shortDay(a.date) }}</p>
    <div class="mt-2 flex flex-wrap items-center justify-between gap-x-2 gap-y-1.5">
      <template v-if="!hideWorker">
        <WorkerChip v-if="a.worker" :name="firstName" :color="a.worker.color" small class="min-w-0" />
        <span v-else class="text-xs font-semibold text-red-600">Sin asignar</span>
      </template>
      <span v-else />
      <span class="ml-auto flex shrink-0 items-center gap-2">
        <img
          v-if="a.photoUrl"
          :src="thumbUrl(a.photoUrl, 64)"
          alt="Tiene foto"
          loading="lazy"
          draggable="false"
          class="size-7 rounded-md object-cover"
        />
        <span
          v-if="a.checklist.length"
          class="flex items-center gap-0.5 text-xs font-medium"
          :class="checked === a.checklist.length ? 'text-emerald-700' : 'text-slate-500'"
          :aria-label="`Checklist: ${checked} de ${a.checklist.length}`"
        >
          <ListChecks class="size-3.5" aria-hidden="true" />{{ checked }}/{{ a.checklist.length }}
        </span>
        <StickyNote v-if="a.note" class="size-4 text-amber-600" aria-label="Tiene nota" />
        <DifficultyDots :value="a.zone.difficulty" />
      </span>
    </div>
  </div>
</template>
