import { defineStore } from 'pinia'
import { ref } from 'vue'

export type ToastKind = 'info' | 'success' | 'error'
export interface Toast {
  id: number
  kind: ToastKind
  text: string
  action?: { label: string; run: () => void }
}

let nextId = 1

export const useUiStore = defineStore('ui', () => {
  const toasts = ref<Toast[]>([])
  /** Requests lentas en curso (cold start de Render). */
  const slowRequests = ref(0)

  function toast(text: string, kind: ToastKind = 'info', opts: { action?: Toast['action']; timeout?: number } = {}) {
    const id = nextId++
    toasts.value.push({ id, kind, text, action: opts.action })
    const timeout = opts.timeout ?? (kind === 'error' ? 5000 : 3000)
    if (timeout > 0) setTimeout(() => dismiss(id), timeout)
    return id
  }

  function dismiss(id: number) {
    toasts.value = toasts.value.filter((t) => t.id !== id)
  }

  return { toasts, slowRequests, toast, dismiss }
})
