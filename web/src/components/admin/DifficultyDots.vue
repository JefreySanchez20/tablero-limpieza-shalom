<script setup lang="ts">
defineProps<{ value: number }>()
const labels = ['', 'Fácil', 'Media', 'Pesada']
</script>

<template>
  <span class="inline-flex gap-0.5" :aria-label="`Dificultad: ${labels[value]}`" role="img">
    <span v-for="i in 3" :key="i" class="size-1.5 rounded-full" :class="i <= value ? 'bg-slate-600' : 'bg-slate-300'" />
  </span>
</template>
