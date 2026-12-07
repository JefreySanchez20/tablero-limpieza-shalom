<script setup lang="ts">
defineProps<{ message?: string | null; id?: string }>()
</script>

<template>
  <p v-if="message" :id="id" class="mt-1 text-sm font-medium text-red-700" role="alert">{{ message }}</p>
</template>
