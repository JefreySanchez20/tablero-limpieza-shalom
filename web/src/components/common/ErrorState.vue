<script setup lang="ts">
import { CloudOff } from 'lucide-vue-next'
import AppButton from './AppButton.vue'

defineProps<{ message?: string }>()
const emit = defineEmits<{ retry: [] }>()
</script>

<template>
  <div class="flex flex-col items-center justify-center px-6 py-12 text-center">
    <CloudOff class="mb-3 size-12 text-slate-300" aria-hidden="true" />
    <p class="text-lg font-semibold text-slate-700">No se pudo cargar</p>
    <p class="mt-1 text-slate-500">{{ message ?? 'Revisa tu conexión e intenta de nuevo.' }}</p>
    <AppButton class="mt-4" variant="secondary" @click="emit('retry')">Reintentar</AppButton>
  </div>
</template>
