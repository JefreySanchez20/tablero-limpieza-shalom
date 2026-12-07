<script setup lang="ts">
import { computed, ref } from 'vue'
import { Copy, Eraser, MessageCircle, Sparkles } from 'lucide-vue-next'
import GenerateDialog from './GenerateDialog.vue'
import ShareDialog from './ShareDialog.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import { adminApi } from '@/api/admin'
import { useBoardStore } from '@/stores/board'
import { useUiStore } from '@/stores/ui'
import { addDays, todayLima, weekRange } from '@/lib/dates'

const store = useBoardStore()
const ui = useUiStore()

const open = ref<'generate' | 'duplicate' | 'share' | 'clear' | null>(null)
const busy = ref(false)

const days = computed(() => store.board?.days.map((d) => d.date) ?? [])
const prevWeek = computed(() => addDays(store.weekStart, -7))
const pendingCount = computed(
  () => store.board?.days.reduce((n, d) => n + d.assignments.filter((a) => a.status === 'PENDING').length, 0) ?? 0,
)

async function run(fn: () => Promise<void>, ok: string | (() => string)) {
  busy.value = true
  try {
    await fn()
    ui.toast(typeof ok === 'string' ? ok : ok(), 'success')
    open.value = null
  } catch {
    /* toast del cliente */
  } finally {
    busy.value = false
  }
}

function count() {
  return store.board?.days.reduce((n, d) => n + d.assignments.length, 0) ?? 0
}

const generate = (overwrite: boolean) => {
  const before = count()
  return run(
    async () => store.setBoard(await adminApi.generate(store.weekStart, overwrite)),
    () => (overwrite ? 'Semana generada de nuevo' : count() === before ? 'No faltaba ninguna zona' : `Se agregaron ${count() - before} tarjetas`),
  )
}

const duplicate = () => {
  const before = count()
  return run(
    async () => store.setBoard(await adminApi.duplicate(prevWeek.value, store.weekStart)),
    () => {
      const added = count() - before
      return added === 0 ? 'No había nada nuevo para copiar' : `Se copiaron ${added} tarjetas`
    },
  )
}

const clear = () =>
  run(async () => {
    await adminApi.clearWeek(store.weekStart)
    await store.reloadBoard()
  }, 'Pendientes borradas')

const btn = 'inline-flex h-10 shrink-0 items-center gap-2 rounded-xl border border-slate-300 bg-white px-3 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50'
</script>

<template>
  <div class="flex gap-2 overflow-x-auto px-4 pb-3" role="toolbar" aria-label="Acciones de la semana">
    <button :class="[btn, '!border-brand-600 !bg-brand-600 !text-white hover:!bg-brand-700']" :disabled="!store.board" @click="open = 'generate'">
      <Sparkles class="size-4" aria-hidden="true" /> Generar semana
    </button>
    <button :class="btn" :disabled="!store.board" @click="open = 'duplicate'">
      <Copy class="size-4" aria-hidden="true" /> Copiar semana anterior
    </button>
    <button :class="btn" :disabled="!store.board" @click="open = 'share'">
      <MessageCircle class="size-4" aria-hidden="true" /> Compartir por WhatsApp
    </button>
    <button :class="btn" :disabled="!store.board || pendingCount === 0" @click="open = 'clear'">
      <Eraser class="size-4" aria-hidden="true" /> Limpiar semana
    </button>
  </div>

  <GenerateDialog :open="open === 'generate'" :week-start="store.weekStart" :loading="busy" @close="open = null" @confirm="generate" />
  <ConfirmDialog
    :open="open === 'duplicate'"
    title="Copiar semana anterior"
    :message="`Se copiarán las tarjetas de la semana ${weekRange(prevWeek)} a esta semana, todas como pendientes. Las zonas que ya estén en un día no se duplican; si el trabajador falta o está desactivado, la tarjeta queda sin asignar.`"
    confirm-label="Copiar"
    :loading="busy"
    @close="open = null"
    @confirm="duplicate"
  />
  <ShareDialog :open="open === 'share'" :days="days" :initial-day="todayLima()" @close="open = null" />
  <ConfirmDialog
    :open="open === 'clear'"
    title="Limpiar semana"
    :message="`Se borrarán las ${pendingCount} tarjetas pendientes de esta semana. Las hechas y las “no se hizo” se conservan.`"
    confirm-label="Borrar pendientes"
    danger
    :loading="busy"
    @close="open = null"
    @confirm="clear"
  />
</template>
