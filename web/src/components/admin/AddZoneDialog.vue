<script setup lang="ts">
import { computed, ref } from 'vue'
import AppModal from '@/components/common/AppModal.vue'
import DifficultyDots from './DifficultyDots.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import type { ZoneDto } from '@/api/types'
import { isoDay, longDate } from '@/lib/dates'

const props = defineProps<{ open: boolean; date: string | null; zones: ZoneDto[]; takenZoneIds: number[]; workerName?: string }>()
const emit = defineEmits<{ close: []; pick: [zone: ZoneDto] }>()
const busy = ref(false)

const available = computed(() => {
  if (!props.date) return []
  const day = isoDay(props.date)
  return props.zones
    .filter((z) => !props.takenZoneIds.includes(z.id))
    .map((z) => ({ zone: z, usual: z.daysOfWeek.includes(day) }))
    .sort((a, b) => Number(b.usual) - Number(a.usual))
})

const title = computed(() => (props.date ? `Agregar zona · ${longDate(props.date)}` : 'Agregar zona'))
</script>

<template>
  <AppModal :open="open" :title="title" @close="emit('close')">
    <p v-if="workerName" class="mb-3 text-sm text-slate-600">Se asignará a <strong>{{ workerName }}</strong>.</p>
    <EmptyState v-if="!available.length" title="No hay zonas libres" text="Todas las zonas activas ya están en este día." />
    <ul v-else class="divide-y divide-slate-100 rounded-xl border border-slate-200">
      <li v-for="{ zone, usual } in available" :key="zone.id">
        <button
          class="flex w-full items-center justify-between gap-3 px-4 py-3 text-left hover:bg-slate-50 disabled:opacity-50"
          :disabled="busy"
          @click="emit('pick', zone)"
        >
          <span>
            <span class="font-medium">{{ zone.name }}</span>
            <span v-if="!usual" class="ml-2 text-xs text-slate-500">(no suele tocar este día)</span>
          </span>
          <DifficultyDots :value="zone.difficulty" />
        </button>
      </li>
    </ul>
  </AppModal>
</template>
