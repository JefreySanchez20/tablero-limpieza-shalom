<script setup lang="ts">
import { LoaderCircle } from 'lucide-vue-next'
import { useUiStore } from '@/stores/ui'

const ui = useUiStore()
</script>

<template>
  <Transition
    enter-active-class="transition duration-200"
    enter-from-class="-translate-y-full"
    leave-active-class="transition duration-200"
    leave-to-class="-translate-y-full"
  >
    <div
      v-if="ui.slowRequests > 0"
      role="status"
      class="fixed inset-x-0 top-0 z-[70] flex items-center justify-center gap-2 bg-amber-100 px-4 py-2 pt-safe text-sm font-medium text-amber-900 shadow"
    >
      <LoaderCircle class="size-4 animate-spin" aria-hidden="true" />
      Despertando el servidor, un momento…
    </div>
  </Transition>
</template>
