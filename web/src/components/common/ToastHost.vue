<script setup lang="ts">
import { CircleAlert, CircleCheck, Info, X } from 'lucide-vue-next'
import { useUiStore } from '@/stores/ui'

const ui = useUiStore()
const icons = { info: Info, success: CircleCheck, error: CircleAlert }
</script>

<template>
  <div class="pointer-events-none fixed inset-x-0 top-3 z-[60] flex flex-col items-center gap-2 px-4 pt-safe" aria-live="polite">
    <TransitionGroup
      enter-active-class="transition duration-200 ease-out"
      enter-from-class="-translate-y-2 opacity-0"
      leave-active-class="transition duration-150 ease-in"
      leave-to-class="opacity-0"
    >
      <div
        v-for="t in ui.toasts"
        :key="t.id"
        role="status"
        class="pointer-events-auto flex w-full max-w-md items-center gap-3 rounded-xl px-4 py-3 text-white shadow-lg"
        :class="{ 'bg-slate-800': t.kind === 'info', 'bg-emerald-700': t.kind === 'success', 'bg-red-700': t.kind === 'error' }"
      >
        <component :is="icons[t.kind]" class="size-5 shrink-0" aria-hidden="true" />
        <span class="flex-1 text-sm font-medium">{{ t.text }}</span>
        <button
          v-if="t.action"
          class="rounded-lg bg-white/20 px-3 py-1.5 text-sm font-semibold hover:bg-white/30"
          @click="t.action.run(); ui.dismiss(t.id)"
        >
          {{ t.action.label }}
        </button>
        <button class="rounded-lg p-1 hover:bg-white/20" aria-label="Cerrar aviso" @click="ui.dismiss(t.id)">
          <X class="size-4" />
        </button>
      </div>
    </TransitionGroup>
  </div>
</template>
