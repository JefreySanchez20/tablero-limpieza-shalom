<script setup lang="ts">
import { watch } from 'vue'
import { useRegisterSW } from 'virtual:pwa-register/vue'
import { useUiStore } from '@/stores/ui'

const ui = useUiStore()
const { needRefresh, updateServiceWorker } = useRegisterSW({
  onRegisteredSW(_url, registration) {
    // Revisar si hay versión nueva cada hora mientras la app está abierta.
    if (registration) setInterval(() => registration.update().catch(() => {}), 60 * 60 * 1000)
  },
})

watch(needRefresh, (value) => {
  if (!value) return
  ui.toast('Hay una nueva versión', 'info', {
    timeout: 0,
    action: { label: 'Actualizar', run: () => updateServiceWorker(true) },
  })
})
</script>

<template>
  <span class="hidden" />
</template>
