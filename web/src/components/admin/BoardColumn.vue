<script setup lang="ts">
// Columna genérica del tablero (un día o un trabajador) con drag & drop.
import { VueDraggable, type DraggableEvent } from 'vue-draggable-plus'
import { Plus } from 'lucide-vue-next'
import type { AssignmentDto } from '@/api/types'
import AssignmentCard from './AssignmentCard.vue'

defineProps<{
  colKey: string
  title: string
  subtitle?: string
  highlight?: boolean
  danger?: boolean
  showDate?: boolean
  hideWorker?: boolean
  addLabel?: string
}>()
const items = defineModel<AssignmentDto[]>({ required: true })
const emit = defineEmits<{ open: [a: AssignmentDto]; add: []; end: [evt: DraggableEvent] }>()
</script>

<template>
  <section
    class="flex w-[85vw] max-w-sm shrink-0 snap-center flex-col rounded-2xl border bg-slate-50 lg:w-auto lg:max-w-none lg:min-w-0"
    :class="highlight ? 'border-brand-500 ring-1 ring-brand-500' : danger ? 'border-red-200' : 'border-slate-200'"
    :data-col="colKey"
  >
    <header class="flex items-start justify-between gap-2 px-3 pt-3 pb-2">
      <div class="min-w-0">
        <h3 class="truncate font-semibold" :class="highlight && 'text-brand-700'">{{ title }}</h3>
        <p v-if="subtitle" class="text-xs text-slate-500">{{ subtitle }}</p>
        <slot name="header" />
      </div>
      <button class="rounded-lg p-1.5 text-slate-600 hover:bg-slate-200" :aria-label="addLabel ?? 'Agregar zona'" @click="emit('add')">
        <Plus class="size-5" />
      </button>
    </header>
    <VueDraggable
      v-model="items"
      :data-col="colKey"
      group="board"
      :delay="200"
      :delay-on-touch-only="true"
      :animation="150"
      ghost-class="drag-ghost"
      chosen-class="drag-chosen"
      class="flex min-h-24 flex-1 flex-col gap-2 px-3 pb-3"
      @end="(e: DraggableEvent) => emit('end', e)"
    >
      <AssignmentCard
        v-for="a in items"
        :key="a.id"
        :a="a"
        :show-date="showDate"
        :hide-worker="hideWorker"
        @open="emit('open', a)"
      />
    </VueDraggable>
  </section>
</template>
