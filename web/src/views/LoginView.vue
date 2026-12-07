<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import AppButton from '@/components/common/AppButton.vue'
import { homeFor, LAST_USERNAME_KEY, useAuthStore } from '@/stores/auth'
import { getItem } from '@/lib/storage'
import { timeLima } from '@/lib/dates'
import type { ApiError } from '@/api/types'

const auth = useAuthStore()
const router = useRouter()

/** Si ya entró antes en este celular, su usuario aparece escrito. */
const username = ref(getItem(LAST_USERNAME_KEY) ?? '')
const password = ref('')
const error = ref<string | null>(null)
const loading = ref(false)

async function submit() {
  if (!username.value.trim() || !password.value) {
    error.value = 'Completa usuario y contraseña o PIN.'
    return
  }
  loading.value = true
  error.value = null
  try {
    const user = await auth.login(username.value, password.value)
    router.replace(homeFor(user.role))
  } catch (e) {
    const err = e as ApiError
    password.value = ''
    if (err.status === 401) error.value = 'Usuario, contraseña o PIN incorrecto'
    else if (err.status === 423) error.value = err.lockedUntil ? `Cuenta bloqueada hasta las ${timeLima(err.lockedUntil)}` : 'Cuenta bloqueada por unos minutos'
    else if (err.status === 403) error.value = 'Tu usuario está desactivado, habla con tu jefe'
    else error.value = err.message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="worker-ui mx-auto flex min-h-dvh max-w-sm flex-col justify-center px-5 py-8 pt-safe pb-safe">
    <div class="mb-8 flex flex-col items-center text-center">
      <img src="/logo.webp" alt="Logo" width="80" height="80" class="mb-3 size-20 rounded-2xl shadow-sm" />
      <h1 class="text-2xl font-bold">Tablero de Limpieza</h1>
    </div>

    <form class="flex flex-col gap-4" @submit.prevent="submit">
      <div>
        <label for="username" class="mb-1 block font-medium">Usuario</label>
        <input
          id="username"
          v-model="username"
          type="text"
          autocomplete="username"
          autocapitalize="none"
          autocorrect="off"
          spellcheck="false"
          class="h-14 w-full rounded-xl border border-slate-300 px-4 text-lg"
        />
      </div>
      <div>
        <label for="password" class="mb-1 block font-medium">Contraseña o PIN</label>
        <input
          id="password"
          v-model="password"
          type="password"
          autocomplete="current-password"
          class="h-14 w-full rounded-xl border border-slate-300 px-4 text-lg"
        />
        <p class="mt-1 text-sm text-slate-500">El jefe usa su contraseña. Los demás, su PIN.</p>
      </div>
      <p v-if="error" role="alert" class="font-medium text-red-700">{{ error }}</p>
      <AppButton size="lg" type="submit" block :loading="loading">Entrar</AppButton>
    </form>
  </main>
</template>
