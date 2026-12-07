<script setup lang="ts">
import { useRouter } from 'vue-router'
import { CalendarOff, ChartNoAxesColumn, LayoutGrid, LogOut, MapPin, UserRound, Users } from 'lucide-vue-next'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()

/** En PC el botón está siempre a la vista; en el celular se cierra sesión desde Cuenta. */
function logout() {
  auth.logout()
  router.replace('/login')
}

// `short` se usa en las pestañas de abajo del celular (6 pestañas en ~390 px).
const tabs = [
  { to: '/admin/tablero', label: 'Tablero', short: 'Tablero', icon: LayoutGrid },
  { to: '/admin/zonas', label: 'Zonas', short: 'Zonas', icon: MapPin },
  { to: '/admin/trabajadores', label: 'Trabajadores', short: 'Equipo', icon: Users },
  { to: '/admin/ausencias', label: 'Ausencias', short: 'Faltas', icon: CalendarOff },
  { to: '/admin/resumen', label: 'Resumen', short: 'Resumen', icon: ChartNoAxesColumn },
  { to: '/admin/cuenta', label: 'Cuenta', short: 'Cuenta', icon: UserRound },
]
</script>

<template>
  <div class="flex min-h-dvh flex-col">
    <header class="sticky top-0 z-30 border-b border-slate-200 bg-white/95 pt-safe backdrop-blur">
      <div class="flex h-14 items-center gap-6 px-4">
        <RouterLink to="/admin/tablero" class="flex items-center gap-2 font-bold">
          <img src="/logo.webp" alt="Logo" width="28" height="28" class="size-7 rounded-md" />
          <span>Limpieza</span>
        </RouterLink>
        <nav class="hidden gap-1 lg:flex" aria-label="Navegación">
          <RouterLink
            v-for="t in tabs"
            :key="t.to"
            :to="t.to"
            class="flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-medium text-slate-600 hover:bg-slate-100"
            active-class="!bg-brand-50 !text-brand-700"
          >
            <component :is="t.icon" class="size-4" aria-hidden="true" />
            {{ t.label }}
          </RouterLink>
        </nav>
        <div class="ml-auto hidden items-center gap-3 lg:flex">
          <span class="text-sm text-slate-500">{{ auth.user?.fullName }}</span>
          <button
            type="button"
            class="flex items-center gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
            @click="logout"
          >
            <LogOut class="size-4" aria-hidden="true" /> Cerrar sesión
          </button>
        </div>
      </div>
    </header>

    <main class="flex flex-1 flex-col pb-20 lg:pb-0">
      <RouterView />
    </main>

    <!-- Tabs abajo en el celular -->
    <nav class="fixed inset-x-0 bottom-0 z-40 border-t border-slate-200 bg-white pb-safe lg:hidden" aria-label="Navegación">
      <ul class="flex">
        <li v-for="t in tabs" :key="t.to" class="flex-1">
          <RouterLink
            :to="t.to"
            class="flex h-16 flex-col items-center justify-center gap-0.5 text-[11px] font-medium text-slate-500"
            active-class="!text-brand-700"
            :aria-label="t.label"
          >
            <component :is="t.icon" class="size-6" aria-hidden="true" />
            {{ t.short }}
          </RouterLink>
        </li>
      </ul>
    </nav>
  </div>
</template>
