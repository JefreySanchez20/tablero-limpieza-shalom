<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{ done: number; total: number }>()
const pct = computed(() => (props.total ? Math.round((props.done / props.total) * 100) : 0))
</script>

<template>
  <div>
    <p class="font-semibold text-slate-700">{{ done }} de {{ total }} hechas</p>
    <div class="mt-2 h-3 overflow-hidden rounded-full bg-slate-200" role="progressbar" :aria-valuenow="pct" aria-valuemin="0" aria-valuemax="100">
      <div class="h-full rounded-full bg-emerald-600 transition-all" :style="{ width: pct + '%' }" />
    </div>
  </div>
</template>
