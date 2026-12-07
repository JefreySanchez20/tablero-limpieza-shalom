<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Bell, BellOff, Download, KeyRound, LogOut } from 'lucide-vue-next'
import AppButton from '@/components/common/AppButton.vue'
import FieldError from '@/components/common/FieldError.vue'
import { authApi } from '@/api/auth'
import type { ApiError } from '@/api/types'
import { useUiStore } from '@/stores/ui'
import { useAuthStore } from '@/stores/auth'
import { useTodayStore } from '@/stores/today'
import { canInstall, disablePush, enablePush, isStandalone, promptInstall, pushState, type PushState } from '@/lib/pwa'

const auth = useAuthStore()
const today = useTodayStore()
const router = useRouter()
const ui = useUiStore()

const pin = reactive({ current: '', next: '', repeat: '' })
const pinErrors = ref<Record<string, string>>({})
const savingPin = ref(false)
const showPinForm = ref(false)

async function changePin() {
  pinErrors.value = {}
  if (!pin.current) pinErrors.value.currentPassword = 'Escribe tu PIN actual'
  if (!/^\d{4,6}$/.test(pin.next)) pinErrors.value.newPassword = 'El PIN nuevo debe tener de 4 a 6 números'
  else if (pin.next !== pin.repeat) pinErrors.value.repeat = 'Los dos PIN nuevos no son iguales'
  if (Object.keys(pinErrors.value).length) return
  savingPin.value = true
  try {
    await authApi.changePassword(pin.current, pin.next)
    ui.toast('Listo, tu PIN cambió', 'success')
    pin.current = pin.next = pin.repeat = ''
    showPinForm.value = false
  } catch (e) {
    const err = e as ApiError
    pinErrors.value = err.fields?.currentPassword
      ? { currentPassword: 'El PIN actual no es correcto' }
      : (err.fields ?? { general: err.message })
  } finally {
    savingPin.value = false
  }
}

// ---------- Notificaciones ----------
const push = ref<PushState | null>(null)
const pushBusy = ref(false)
onMounted(async () => (push.value = await pushState()))

async function turnOnPush() {
  pushBusy.value = true
  try {
    push.value = await enablePush()
    if (push.value === 'on') ui.toast('Listo, te avisaremos tus zonas', 'success')
  } catch (e) {
    // Los errores del backend traen `error` y un mensaje en español; los del navegador vienen en inglés.
    const fromApi = e && typeof e === 'object' && 'error' in e
    ui.toast(fromApi ? (e as ApiError).message : 'No se pudieron activar las notificaciones en este navegador. Prueba con Chrome.', 'error')
    push.value = await pushState()
  } finally {
    pushBusy.value = false
  }
}

async function turnOffPush() {
  pushBusy.value = true
  await disablePush()
  push.value = await pushState()
  pushBusy.value = false
}

async function logout() {
  await disablePush() // antes de borrar el token: el DELETE necesita la sesión
  auth.logout()
  today.reset()
  router.replace('/login')
}
</script>

<template>
  <div class="px-4 pt-5 pt-safe">
    <h1 class="mb-5 text-2xl font-bold">Cuenta</h1>

    <section class="mb-6 rounded-2xl border border-slate-200 bg-white p-4">
      <div class="flex items-center gap-3">
        <span class="size-10 rounded-full" :style="{ background: auth.user?.color }" aria-hidden="true" />
        <div>
          <p class="text-lg font-semibold">{{ auth.user?.fullName }}</p>
          <p class="text-slate-500">Usuario: {{ auth.user?.username }}</p>
        </div>
      </div>
    </section>

    <section class="mb-6 rounded-2xl border border-slate-200 bg-white p-4">
      <AppButton v-if="!showPinForm" size="lg" block variant="secondary" @click="showPinForm = true">
        <KeyRound class="size-6" aria-hidden="true" /> Cambiar mi PIN
      </AppButton>
      <form v-else class="space-y-4" @submit.prevent="changePin">
        <h2 class="text-lg font-semibold">Cambiar mi PIN</h2>
        <div>
          <label for="pin-cur" class="mb-1 block font-medium">PIN actual</label>
          <input id="pin-cur" v-model="pin.current" type="password" inputmode="numeric" pattern="[0-9]*" maxlength="6" autocomplete="current-password" class="h-14 w-full rounded-xl border border-slate-300 px-4 text-xl tracking-widest" />
          <FieldError :message="pinErrors.currentPassword" />
        </div>
        <div>
          <label for="pin-new" class="mb-1 block font-medium">PIN nuevo (4 a 6 números)</label>
          <input id="pin-new" v-model="pin.next" type="password" inputmode="numeric" pattern="[0-9]*" maxlength="6" autocomplete="new-password" class="h-14 w-full rounded-xl border border-slate-300 px-4 text-xl tracking-widest" />
          <FieldError :message="pinErrors.newPassword" />
        </div>
        <div>
          <label for="pin-rep" class="mb-1 block font-medium">Repite el PIN nuevo</label>
          <input id="pin-rep" v-model="pin.repeat" type="password" inputmode="numeric" pattern="[0-9]*" maxlength="6" autocomplete="new-password" class="h-14 w-full rounded-xl border border-slate-300 px-4 text-xl tracking-widest" />
          <FieldError :message="pinErrors.repeat" />
        </div>
        <FieldError :message="pinErrors.general" />
        <div class="flex gap-3">
          <AppButton size="lg" variant="secondary" class="flex-1" @click="showPinForm = false">Cancelar</AppButton>
          <AppButton size="lg" type="submit" class="flex-1" :loading="savingPin">Guardar</AppButton>
        </div>
      </form>
    </section>

    <section v-if="push" class="mb-6 rounded-2xl border border-slate-200 bg-white p-4">
      <h2 class="mb-2 flex items-center gap-2 text-lg font-semibold"><Bell class="size-5" aria-hidden="true" /> Notificaciones</h2>
      <template v-if="push === 'on'">
        <p class="mb-3 text-emerald-700">Activadas. Te avisamos a las 6:00 y cuando te asignen una zona.</p>
        <AppButton size="lg" block variant="secondary" :loading="pushBusy" @click="turnOffPush">
          <BellOff class="size-6" aria-hidden="true" /> Desactivar
        </AppButton>
      </template>
      <template v-else-if="push === 'off'">
        <p class="mb-3 text-slate-600">Recibe un aviso a las 6:00 con tus zonas del día.</p>
        <AppButton size="lg" block :loading="pushBusy" @click="turnOnPush">
          <Bell class="size-6" aria-hidden="true" /> Activar notificaciones
        </AppButton>
      </template>
      <div v-else-if="push === 'denied'" class="space-y-2 text-slate-700">
        <p>Las notificaciones están bloqueadas en este navegador. Para activarlas:</p>
        <ol class="list-decimal space-y-1 pl-6">
          <li>Toca el candado o los 3 puntos junto a la dirección.</li>
          <li>Entra a <strong>Configuración del sitio</strong> → <strong>Notificaciones</strong>.</li>
          <li>Elige <strong>Permitir</strong> y vuelve aquí.</li>
        </ol>
      </div>
      <p v-else-if="push === 'needs-install'" class="text-slate-700">
        En iPhone primero instala la app: <strong>Compartir → Agregar a inicio</strong>, ábrela desde ahí y vuelve aquí.
      </p>
      <p v-else class="text-slate-600">Este navegador no permite notificaciones. Usa Chrome.</p>
    </section>

    <div class="space-y-3">
      <AppButton v-if="canInstall && !isStandalone()" size="lg" block variant="secondary" @click="promptInstall()">
        <Download class="size-6" aria-hidden="true" /> Instalar app
      </AppButton>
      <AppButton size="lg" block variant="secondary" @click="logout">
        <LogOut class="size-6" aria-hidden="true" /> Cerrar sesión
      </AppButton>
    </div>
  </div>
</template>
