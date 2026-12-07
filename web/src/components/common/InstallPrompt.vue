<script setup lang="ts">
import { computed, ref } from 'vue'
import { Download, X } from 'lucide-vue-next'
import { canInstall, dismissInstallBanner, installBannerDismissedRecently, isStandalone, promptInstall } from '@/lib/pwa'

const hidden = ref(installBannerDismissedRecently() || isStandalone())
const show = computed(() => canInstall.value && !hidden.value)

function close() {
  dismissInstallBanner()
  hidden.value = true
}
</script>

<template>
  <div v-if="show" class="mx-4 mt-3 flex items-center gap-3 rounded-xl border border-brand-200 bg-brand-50 px-4 py-3">
    <Download class="size-6 shrink-0 text-brand-700" aria-hidden="true" />
    <p class="flex-1 text-base text-brand-800">Instala la app para abrirla más rápido</p>
    <button class="rounded-lg bg-brand-600 px-3 py-2 font-semibold text-white" @click="promptInstall()">Instalar</button>
    <button class="rounded-lg p-2 text-brand-700" aria-label="No mostrar" @click="close">
      <X class="size-5" />
    </button>
  </div>
</template>
