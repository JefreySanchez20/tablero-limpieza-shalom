<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { LogOut, Share, SquarePlus } from 'lucide-vue-next'
import AppButton from '@/components/common/AppButton.vue'
import FieldError from '@/components/common/FieldError.vue'
import { authApi } from '@/api/auth'
import type { ApiError } from '@/api/types'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { canInstall, isIos, isStandalone, promptInstall } from '@/lib/pwa'

const auth = useAuthStore()
const ui = useUiStore()
const router = useRouter()

const form = reactive({ current: '', next: '', repeat: '' })
const errors = ref<Record<string, string>>({})
const saving = ref(false)

async function changePassword() {
  errors.value = {}
  if (!form.current) errors.value.currentPassword = 'Requerido'
  if (form.next.length < 8) errors.value.newPassword = 'Mínimo 8 caracteres'
  else if (form.next !== form.repeat) errors.value.repeat = 'No coincide'
  if (Object.keys(errors.value).length) return
  saving.value = true
  try {
    await authApi.changePassword(form.current, form.next)
    ui.toast('Contraseña cambiada', 'success')
    form.current = form.next = form.repeat = ''
  } catch (e) {
    const err = e as ApiError
    errors.value = err.fields ?? { general: err.message }
  } finally {
    saving.value = false
  }
}

function logout() {
  auth.logout()
  router.replace('/login')
}
</script>

<template>
  <div class="mx-auto w-full max-w-lg space-y-6 px-4 py-4">
    <h1 class="text-xl font-bold">Cuenta</h1>

    <section class="rounded-2xl border border-slate-200 p-4">
      <p class="font-semibold">{{ auth.user?.fullName }}</p>
      <p class="text-sm text-slate-500">Usuario: {{ auth.user?.username }}</p>
    </section>

    <section class="rounded-2xl border border-slate-200 p-4">
      <h2 class="mb-3 font-semibold">Cambiar contraseña</h2>
      <form class="space-y-3" @submit.prevent="changePassword">
        <div>
          <label for="cur" class="mb-1 block text-sm font-medium">Contraseña actual</label>
          <input id="cur" v-model="form.current" type="password" autocomplete="current-password" class="h-11 w-full rounded-xl border border-slate-300 px-3" />
          <FieldError :message="errors.currentPassword" />
        </div>
        <div>
          <label for="new" class="mb-1 block text-sm font-medium">Nueva contraseña</label>
          <input id="new" v-model="form.next" type="password" autocomplete="new-password" class="h-11 w-full rounded-xl border border-slate-300 px-3" />
          <FieldError :message="errors.newPassword" />
        </div>
        <div>
          <label for="rep" class="mb-1 block text-sm font-medium">Repite la nueva contraseña</label>
          <input id="rep" v-model="form.repeat" type="password" autocomplete="new-password" class="h-11 w-full rounded-xl border border-slate-300 px-3" />
          <FieldError :message="errors.repeat" />
        </div>
        <FieldError :message="errors.general" />
        <AppButton type="submit" :loading="saving">Guardar</AppButton>
      </form>
    </section>

    <section v-if="!isStandalone()" class="rounded-2xl border border-slate-200 p-4">
      <h2 class="mb-2 font-semibold">Tener la app en tu pantalla de inicio</h2>
      <AppButton v-if="canInstall" variant="secondary" @click="promptInstall()">Instalar app</AppButton>
      <ol v-else-if="isIos()" class="space-y-2 text-sm text-slate-700">
        <li class="flex items-center gap-2">1. En Safari, toca <Share class="inline size-4" aria-label="Compartir" /> <strong>Compartir</strong>.</li>
        <li class="flex items-center gap-2">2. Elige <SquarePlus class="inline size-4" aria-hidden="true" /> <strong>Agregar a inicio</strong>.</li>
        <li>3. Toca <strong>Agregar</strong>. Listo: se abrirá como una app.</li>
      </ol>
      <p v-else class="text-sm text-slate-600">Desde el menú del navegador elige “Instalar app” o “Agregar a pantalla de inicio”.</p>
    </section>

    <AppButton variant="secondary" block @click="logout"><LogOut class="size-5" aria-hidden="true" /> Cerrar sesión</AppButton>
  </div>
</template>
