<script setup lang="ts">
import type { Component } from 'vue'

defineProps<{ icon?: Component; title: string; text?: string }>()
</script>

<template>
  <div class="flex flex-col items-center justify-center px-6 py-12 text-center">
    <component :is="icon" v-if="icon" class="mb-3 size-12 text-slate-300" aria-hidden="true" />
    <p class="text-lg font-semibold text-slate-700">{{ title }}</p>
    <p v-if="text" class="mt-1 text-slate-500">{{ text }}</p>
    <div v-if="$slots.default" class="mt-4"><slot /></div>
  </div>
</template>
