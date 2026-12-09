<script setup lang="ts">
import { Camera, Check, ChevronRight, Undo2 } from 'lucide-vue-next'
import type { AssignmentDto } from '@/api/types'
import { timeLima } from '@/lib/dates'

defineProps<{ task: AssignmentDto; busy?: boolean; readonly?: boolean }>()
const emit = defineEmits<{ open: []; toggle: [] }>()
</script>

<template>
  <article
    class="overflow-hidden rounded-2xl border-2 bg-white shadow-sm"
    :class="task.status === 'DONE' ? 'border-emerald-500' : 'border-slate-200'"
  >
    <button class="flex w-full items-center gap-3 px-4 py-4 text-left" @click="emit('open')">
      <div class="flex-1">
        <h3 class="text-xl font-bold" :class="task.status === 'DONE' && 'text-slate-500 line-through'">{{ task.zone.name }}</h3>
        <p v-if="task.status === 'DONE' && task.doneAt" class="font-medium text-emerald-700">Hecho a las {{ timeLima(task.doneAt) }}</p>
        <p v-else-if="task.status === 'SKIPPED'" class="font-medium text-slate-500">No se hizo</p>
        <p v-else-if="task.checklist.length" class="text-slate-500">
          {{ task.checklist.filter((c) => c.done).length }} de {{ task.checklist.length }} revisadas
        </p>
      </div>
      <ChevronRight class="size-6 text-slate-400" aria-hidden="true" />
    </button>
    <div v-if="!readonly && task.status !== 'SKIPPED'" class="border-t border-slate-100 p-3">
      <!-- Sin foto no se puede marcar hecho: el botón lleva al detalle para tomarla. -->
      <button
        v-if="task.status !== 'DONE' && !task.photoUrl"
        class="press flex h-14 w-full items-center justify-center gap-2 rounded-xl bg-brand-600 text-lg font-bold text-white active:bg-brand-800"
        @click="emit('open')"
      >
        <Camera class="size-6" aria-hidden="true" /> Tomar foto
      </button>
      <button
        v-else-if="task.status !== 'DONE'"
        class="press flex h-14 w-full items-center justify-center gap-2 rounded-xl bg-emerald-600 text-lg font-bold text-white active:bg-emerald-800 disabled:opacity-60"
        :disabled="busy"
        @click="emit('toggle')"
      >
        <Check class="size-6" aria-hidden="true" /> Hecho
      </button>
      <button
        v-else
        class="press flex h-14 w-full items-center justify-center gap-2 rounded-xl border border-slate-300 text-lg font-semibold text-slate-700 active:bg-slate-100 disabled:opacity-60"
        :disabled="busy"
        @click="emit('toggle')"
      >
        <Undo2 class="size-5" aria-hidden="true" /> Deshacer
      </button>
    </div>
  </article>
</template>
