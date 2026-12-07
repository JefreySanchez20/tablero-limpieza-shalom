<script setup lang="ts">
import { Check } from 'lucide-vue-next'

defineProps<{ text: string; done: boolean; disabled?: boolean }>()
const emit = defineEmits<{ toggle: [] }>()
</script>

<template>
  <button
    type="button"
    role="checkbox"
    :aria-checked="done"
    :disabled="disabled"
    class="flex min-h-16 w-full items-center gap-4 px-4 py-3 text-left active:bg-slate-50 disabled:opacity-60"
    @click="emit('toggle')"
  >
    <span
      class="flex size-9 shrink-0 items-center justify-center rounded-lg border-2 transition-colors"
      :class="done ? 'border-emerald-600 bg-emerald-600 text-white' : 'border-slate-400 bg-white'"
      aria-hidden="true"
    >
      <Transition name="check"><Check v-if="done" class="size-6" stroke-width="3" /></Transition>
    </span>
    <span :class="done && 'text-slate-500 line-through'">{{ text }}</span>
  </button>
</template>
