<script setup lang="ts">
import { onBeforeUnmount, ref, watch, nextTick } from 'vue'
import { X } from 'lucide-vue-next'

const props = defineProps<{ open: boolean; title: string; wide?: boolean }>()
const emit = defineEmits<{ close: [] }>()
const panel = ref<HTMLElement | null>(null)

function onKey(e: KeyboardEvent) {
  if (e.key === 'Escape') emit('close')
}

watch(
  () => props.open,
  async (open) => {
    if (open) {
      document.addEventListener('keydown', onKey)
      document.body.style.overflow = 'hidden'
      await nextTick()
      panel.value?.querySelector<HTMLElement>('[autofocus], input, select, textarea, button')?.focus()
    } else {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = ''
    }
  },
  { immediate: true },
)
onBeforeUnmount(() => {
  document.removeEventListener('keydown', onKey)
  document.body.style.overflow = ''
})
</script>

<template>
  <Teleport to="body">
    <!-- Animaciones en style.css (.modal-*). La duración va explícita porque se animan los hijos, no la raíz. -->
    <Transition name="modal" :duration="{ enter: 400, leave: 220 }">
      <div v-if="open" class="fixed inset-0 z-50 flex items-end justify-center sm:items-center sm:p-4">
        <div class="modal-backdrop absolute inset-0 bg-slate-900/40" aria-hidden="true" @click="emit('close')" />
        <div
          ref="panel"
          role="dialog"
          aria-modal="true"
          :aria-label="title"
          class="modal-panel relative flex max-h-[92dvh] w-full flex-col rounded-t-2xl bg-white shadow-xl sm:rounded-2xl"
          :class="wide ? 'sm:max-w-2xl' : 'sm:max-w-md'"
        >
          <header class="flex items-center justify-between border-b border-slate-200 px-4 py-3">
            <h2 class="text-lg font-semibold">{{ title }}</h2>
            <button class="press rounded-lg p-2 text-slate-500 hover:bg-slate-100" aria-label="Cerrar" @click="emit('close')">
              <X class="size-5" />
            </button>
          </header>
          <div class="overflow-y-auto px-4 py-4">
            <slot />
          </div>
          <footer v-if="$slots.footer" class="flex justify-end gap-2 border-t border-slate-200 px-4 py-3 pb-safe">
            <slot name="footer" />
          </footer>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>
