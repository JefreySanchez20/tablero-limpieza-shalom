<script setup lang="ts">
defineProps<{ name: string; color: string; small?: boolean }>()
</script>

<template>
  <span
    class="inline-flex max-w-full items-center gap-1.5 rounded-full border border-slate-200 bg-white font-medium text-slate-700"
    :class="small ? 'px-2 py-0.5 text-xs' : 'px-2.5 py-1 text-sm'"
  >
    <span class="size-2.5 shrink-0 rounded-full" :style="{ background: color }" aria-hidden="true" />
    <span class="truncate">{{ name }}</span>
  </span>
</template>
