<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Delete, LogIn } from 'lucide-vue-next'
import AppButton from '@/components/common/AppButton.vue'
import { homeFor, LAST_USERNAME_KEY, useAuthStore } from '@/stores/auth'
import { getItem } from '@/lib/storage'
import { timeLima } from '@/lib/dates'
import type { ApiError } from '@/api/types'

const auth = useAuthStore()
const router = useRouter()

const rememberedUser = ref<string | null>(getItem(LAST_USERNAME_KEY))
const username = ref(rememberedUser.value ?? '')
const password = ref('')
const error = ref<string | null>(null)
const loading = ref(false)

/** Modo PIN: ya entró antes en este celular → solo se pide el PIN con teclado grande. */
const pinMode = computed(() => !!rememberedUser.value)
const PIN_MAX = 6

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
    if (err.status === 401) error.value = 'Usuario o PIN incorrecto'
    else if (err.status === 423) error.value = err.lockedUntil ? `Cuenta bloqueada hasta las ${timeLima(err.lockedUntil)}` : 'Cuenta bloqueada por unos minutos'
    else if (err.status === 403) error.value = 'Tu usuario está desactivado, habla con tu jefe'
    else error.value = err.message
  } finally {
    loading.value = false
  }
}

function press(digit: string) {
  if (loading.value || password.value.length >= PIN_MAX) return
  error.value = null
  password.value += digit
}

function backspace() {
  password.value = password.value.slice(0, -1)
}

function notMe() {
  auth.forgetUsername()
  rememberedUser.value = null
  username.value = ''
  password.value = ''
  error.value = null
}
</script>

<template>
  <main class="worker-ui mx-auto flex min-h-dvh max-w-sm flex-col justify-center px-5 py-8 pt-safe pb-safe">
    <div class="mb-8 flex flex-col items-center text-center">
      <img src="/logo.webp" alt="Logo" width="80" height="80" class="mb-3 size-20 rounded-2xl shadow-sm" />
      <h1 class="text-2xl font-bold">Tablero de Limpieza</h1>
    </div>

    <!-- Modo PIN con teclado en pantalla -->
    <form v-if="pinMode" class="flex flex-col items-center" @submit.prevent="submit">
      <p class="text-lg">Hola, <strong>{{ rememberedUser }}</strong></p>
      <label for="pin" class="mt-1 text-slate-600">Ingresa tu PIN</label>
      <input
        id="pin"
        v-model="password"
        class="sr-only"
        type="password"
        inputmode="numeric"
        autocomplete="current-password"
        :maxlength="PIN_MAX"
        pattern="[0-9]*"
      />
      <div class="my-5 flex h-6 gap-3" aria-hidden="true">
        <span
          v-for="i in PIN_MAX"
          :key="i"
          class="size-4 rounded-full border-2"
          :class="i <= password.length ? 'border-brand-600 bg-brand-600' : 'border-slate-300'"
        />
      </div>

      <p v-if="error" role="alert" class="mb-3 text-center font-medium text-red-700">{{ error }}</p>

      <div class="grid w-full max-w-[17rem] grid-cols-3 gap-3">
        <button
          v-for="n in ['1', '2', '3', '4', '5', '6', '7', '8', '9']"
          :key="n"
          type="button"
          class="h-16 rounded-2xl bg-slate-100 text-2xl font-semibold active:bg-slate-300"
          @click="press(n)"
        >
          {{ n }}
        </button>
        <button type="button" class="flex h-16 items-center justify-center rounded-2xl active:bg-slate-200" aria-label="Borrar" @click="backspace">
          <Delete class="size-7" />
        </button>
        <button type="button" class="h-16 rounded-2xl bg-slate-100 text-2xl font-semibold active:bg-slate-300" @click="press('0')">0</button>
        <button
          type="submit"
          class="flex h-16 items-center justify-center rounded-2xl bg-brand-600 text-white active:bg-brand-800 disabled:opacity-50"
          :disabled="password.length < 4 || loading"
          aria-label="Entrar"
        >
          <LogIn class="size-7" />
        </button>
      </div>

      <AppButton class="mt-6 w-full max-w-[17rem]" size="lg" type="submit" :loading="loading" :disabled="password.length < 4">
        Entrar
      </AppButton>
      <button type="button" class="mt-4 py-2 text-base font-medium text-brand-700 underline" @click="notMe">No soy yo</button>
    </form>

    <!-- Formulario normal -->
    <form v-else class="flex flex-col gap-4" @submit.prevent="submit">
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
          inputmode="numeric"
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
