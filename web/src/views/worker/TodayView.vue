<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { PartyPopper, RefreshCw, WifiOff } from 'lucide-vue-next'
import ProgressHeader from '@/components/worker/ProgressHeader.vue'
import TaskCard from '@/components/worker/TaskCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ErrorState from '@/components/common/ErrorState.vue'
import { useAuthStore } from '@/stores/auth'
import { useTodayStore } from '@/stores/today'
import { useUiStore } from '@/stores/ui'
import { longDate, todayLima } from '@/lib/dates'
import type { AssignmentDto } from '@/api/types'

const auth = useAuthStore()
const today = useTodayStore()
const ui = useUiStore()
const router = useRouter()

const firstName = (auth.user?.fullName ?? '').split(' ')[0]

function onVisible() {
  if (document.visibilityState === 'visible') today.load()
}

onMounted(() => {
  today.load()
  document.addEventListener('visibilitychange', onVisible)
})
onBeforeUnmount(() => document.removeEventListener('visibilitychange', onVisible))

async function toggle(task: AssignmentDto) {
  const status = task.status === 'DONE' ? 'PENDING' : 'DONE'
  try {
    await today.patch(task.id, { status })
    if (status === 'DONE') ui.toast(`${task.zone.name}: ¡hecho!`, 'success')
  } catch {
    /* el cliente ya mostró el error */
  }
}
</script>

<template>
  <div class="px-4 pt-5 pt-safe">
    <header class="mb-5">
      <div class="flex items-start justify-between gap-2">
        <div>
          <h1 class="text-2xl font-bold">Hola, {{ firstName }}</h1>
          <p class="text-slate-600">{{ longDate(todayLima()) }}</p>
        </div>
        <button
          class="flex h-12 items-center gap-2 rounded-xl border border-slate-300 bg-white px-3 font-medium text-slate-700 active:bg-slate-100"
          :disabled="today.loading"
          @click="today.load()"
        >
          <RefreshCw class="size-5" :class="today.loading && 'animate-spin'" aria-hidden="true" />
          Actualizar
        </button>
      </div>
      <ProgressHeader v-if="today.items.length" class="mt-4" :done="today.doneCount" :total="today.items.length" />
    </header>

    <div v-if="today.fromCache" class="mb-4 flex items-center gap-2 rounded-xl bg-amber-100 px-4 py-3 text-amber-900" role="status">
      <WifiOff class="size-5 shrink-0" aria-hidden="true" />
      Sin conexión, mostrando datos guardados
    </div>

    <div v-if="!today.loaded && today.loading" class="space-y-4" aria-busy="true">
      <div v-for="i in 3" :key="i" class="skeleton h-36" />
    </div>
    <ErrorState v-else-if="!today.loaded && today.error" @retry="today.load()" />
    <EmptyState v-else-if="today.loaded && !today.items.length" :icon="PartyPopper" title="Hoy no tienes zonas asignadas" />
    <div v-else class="space-y-4">
      <TaskCard
        v-for="t in today.items"
        :key="t.id"
        :task="t"
        :busy="today.busyIds.has(t.id)"
        :readonly="today.fromCache"
        @open="router.push(`/hoy/${t.id}`)"
        @toggle="toggle(t)"
      />
    </div>
  </div>
</template>
