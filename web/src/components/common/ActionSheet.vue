<script setup lang="ts">
// Bottom sheet en el celular, panel centrado en pantallas grandes.
import AppModal from './AppModal.vue'

defineProps<{ open: boolean; title: string }>()
const emit = defineEmits<{ close: [] }>()
</script>

<template>
  <AppModal :open="open" :title="title" @close="emit('close')">
    <slot />
    <template v-if="$slots.footer" #footer>
      <slot name="footer" />
    </template>
  </AppModal>
</template>
