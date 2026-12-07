<script setup lang="ts">
import { CalendarDays, House, UserRound } from 'lucide-vue-next'
import InstallPrompt from '@/components/common/InstallPrompt.vue'

const tabs = [
  { to: '/hoy', label: 'Hoy', icon: House },
  { to: '/semana', label: 'Semana', icon: CalendarDays },
  { to: '/cuenta', label: 'Cuenta', icon: UserRound },
]
</script>

<template>
  <div class="worker-ui flex min-h-dvh flex-col bg-slate-50">
    <InstallPrompt />
    <main class="mx-auto w-full max-w-lg flex-1 pb-24">
      <RouterView />
    </main>
    <nav class="fixed inset-x-0 bottom-0 z-40 border-t border-slate-200 bg-white pb-safe" aria-label="Navegación">
      <ul class="mx-auto flex max-w-lg">
        <li v-for="t in tabs" :key="t.to" class="flex-1">
          <RouterLink
            :to="t.to"
            class="flex h-16 flex-col items-center justify-center gap-0.5 text-sm font-medium text-slate-500"
            active-class="!text-brand-700"
          >
            <component :is="t.icon" class="size-6" aria-hidden="true" />
            {{ t.label }}
          </RouterLink>
        </li>
      </ul>
    </nav>
  </div>
</template>
