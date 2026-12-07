<script setup lang="ts">
import { ref, watch } from 'vue'
import AppModal from '@/components/common/AppModal.vue'
import AppButton from '@/components/common/AppButton.vue'
import { weekRange } from '@/lib/dates'

const props = defineProps<{ open: boolean; weekStart: string; loading?: boolean }>()
const emit = defineEmits<{ close: []; confirm: [overwrite: boolean] }>()
const overwrite = ref(false)
watch(() => props.open, (o) => o && (overwrite.value = false))
</script>

<template>
  <AppModal :open="open" :title="`Generar semana · ${weekRange(weekStart)}`" @close="emit('close')">
    <div class="space-y-3 text-slate-700">
      <p>Se reparten las zonas activas en los días que les tocan, de forma pareja:</p>
      <ul class="list-disc space-y-1 pl-5 text-sm">
        <li>A quien tenga menos trabajo (puntos de dificultad) en la semana.</li>
        <li>Rotando: le toca primero a quien hizo esa zona menos veces o hace más tiempo.</li>
        <li>No se asigna a quien está ausente ese día.</li>
      </ul>
      <p class="text-sm">Lo que ya está en el tablero no se toca: solo se agregan las zonas que faltan.</p>
      <label class="flex items-start gap-3 rounded-xl border border-slate-200 p-3">
        <input v-model="overwrite" type="checkbox" class="mt-0.5 size-5 accent-brand-600" />
        <span>
          <span class="font-medium">Rehacer también las pendientes</span>
          <span class="block text-sm text-slate-500">Borra y vuelve a repartir las tarjetas pendientes. Las hechas y las “no se hizo” se respetan.</span>
        </span>
      </label>
    </div>
    <template #footer>
      <AppButton variant="secondary" @click="emit('close')">Cancelar</AppButton>
      <AppButton :loading="loading" @click="emit('confirm', overwrite)">Generar</AppButton>
    </template>
  </AppModal>
</template>
