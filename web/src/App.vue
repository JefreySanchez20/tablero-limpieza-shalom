<script setup lang="ts">
import ToastHost from '@/components/common/ToastHost.vue'
import ServerWakeBanner from '@/components/common/ServerWakeBanner.vue'
import UpdatePrompt from '@/components/common/UpdatePrompt.vue'
</script>

<template>
  <ServerWakeBanner />
  <RouterView />
  <ToastHost />
  <UpdatePrompt />
</template>
