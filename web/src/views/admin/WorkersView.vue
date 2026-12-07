<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { KeyRound, Pencil, Plus, UserX, Users } from 'lucide-vue-next'
import AppButton from '@/components/common/AppButton.vue'
import AppModal from '@/components/common/AppModal.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ErrorState from '@/components/common/ErrorState.vue'
import FieldError from '@/components/common/FieldError.vue'
import WorkerForm from '@/components/admin/WorkerForm.vue'
import CredentialsDialog from '@/components/admin/CredentialsDialog.vue'
import type { ApiError, UserDto } from '@/api/types'
import { adminApi } from '@/api/admin'
import { useUiStore } from '@/stores/ui'

const ui = useUiStore()
const workers = ref<UserDto[]>([])
const loading = ref(true)
const error = ref<string | null>(null)
const showInactive = ref(false)

const formOpen = ref(false)
const editing = ref<UserDto | null>(null)
const credentials = ref<{ title: string; worker: UserDto; pin: string } | null>(null)

const resetFor = ref<UserDto | null>(null)
const newPin = ref('')
const pinError = ref<string | null>(null)
const resetting = ref(false)

const toDeactivate = ref<UserDto | null>(null)
const deactivating = ref(false)

async function load() {
  loading.value = true
  error.value = null
  try {
    workers.value = await adminApi.workers(showInactive.value)
  } catch (e) {
    error.value = (e as { message?: string }).message ?? 'Error'
  } finally {
    loading.value = false
  }
}
onMounted(load)

function openNew() {
  editing.value = null
  formOpen.value = true
}
function openEdit(w: UserDto) {
  editing.value = w
  formOpen.value = true
}
function onSaved(w: UserDto, pin?: string) {
  formOpen.value = false
  if (pin) credentials.value = { title: 'Trabajador creado', worker: w, pin }
  else ui.toast('Cambios guardados', 'success')
  load()
}

function openReset(w: UserDto) {
  resetFor.value = w
  newPin.value = ''
  pinError.value = null
}

async function doReset() {
  const w = resetFor.value
  if (!w) return
  if (!/^\d{4,6}$/.test(newPin.value)) {
    pinError.value = 'El PIN debe tener de 4 a 6 números'
    return
  }
  resetting.value = true
  try {
    await adminApi.resetPin(w.id, newPin.value)
    credentials.value = { title: 'PIN cambiado', worker: w, pin: newPin.value }
    resetFor.value = null
  } catch (e) {
    pinError.value = (e as ApiError).fields?.pin ?? (e as ApiError).message
  } finally {
    resetting.value = false
  }
}

async function doDeactivate() {
  if (!toDeactivate.value) return
  deactivating.value = true
  try {
    await adminApi.deactivateWorker(toDeactivate.value.id)
    ui.toast('Trabajador desactivado', 'success')
    toDeactivate.value = null
    load()
  } catch {
    /* toast */
  } finally {
    deactivating.value = false
  }
}
</script>

<template>
  <div class="mx-auto w-full max-w-3xl px-4 py-4">
    <div class="mb-4 flex items-center justify-between gap-3">
      <h1 class="text-xl font-bold">Trabajadores</h1>
      <AppButton @click="openNew"><Plus class="size-5" aria-hidden="true" /> Nuevo</AppButton>
    </div>
    <label class="mb-3 flex items-center gap-2 text-sm text-slate-600">
      <input v-model="showInactive" type="checkbox" class="size-4 accent-brand-600" @change="load" />
      Ver también los desactivados
    </label>

    <div v-if="loading && !workers.length" class="space-y-2" aria-busy="true">
      <div v-for="i in 4" :key="i" class="skeleton h-16" />
    </div>
    <ErrorState v-else-if="error" :message="error" @retry="load" />
    <EmptyState v-else-if="!workers.length" :icon="Users" title="Aún no hay trabajadores" text="Crea a cada trabajador con su usuario y PIN.">
      <AppButton @click="openNew"><Plus class="size-5" aria-hidden="true" /> Nuevo trabajador</AppButton>
    </EmptyState>

    <ul v-else class="divide-y divide-slate-100 rounded-2xl border border-slate-200 bg-white">
      <li v-for="w in workers" :key="w.id" class="flex items-center gap-3 px-4 py-3" :class="!w.active && 'opacity-60'">
        <span class="size-9 shrink-0 rounded-full" :style="{ background: w.color }" aria-hidden="true" />
        <div class="min-w-0 flex-1">
          <p class="truncate font-semibold">{{ w.fullName }}</p>
          <p class="text-sm text-slate-500">
            {{ w.username }}<span v-if="w.phone"> · {{ w.phone }}</span>
            <span v-if="!w.active" class="ml-1 rounded bg-slate-200 px-1.5 py-0.5 text-xs font-medium text-slate-600">Inactivo</span>
          </p>
        </div>
        <button class="rounded-lg p-2 text-slate-600 hover:bg-slate-100" :aria-label="`Resetear PIN de ${w.fullName}`" title="Resetear PIN" @click="openReset(w)">
          <KeyRound class="size-5" />
        </button>
        <button class="rounded-lg p-2 text-slate-600 hover:bg-slate-100" :aria-label="`Editar ${w.fullName}`" title="Editar" @click="openEdit(w)">
          <Pencil class="size-5" />
        </button>
        <button
          v-if="w.active"
          class="rounded-lg p-2 text-red-600 hover:bg-red-50"
          :aria-label="`Desactivar a ${w.fullName}`"
          title="Desactivar"
          @click="toDeactivate = w"
        >
          <UserX class="size-5" />
        </button>
      </li>
    </ul>

    <WorkerForm :open="formOpen" :worker="editing" @close="formOpen = false" @saved="onSaved" />

    <AppModal :open="!!resetFor" :title="`Resetear PIN de ${resetFor?.fullName ?? ''}`" @close="resetFor = null">
      <form id="reset-form" @submit.prevent="doReset">
        <label for="new-pin" class="mb-1 block font-medium">Nuevo PIN (4 a 6 números)</label>
        <input id="new-pin" v-model="newPin" inputmode="numeric" pattern="[0-9]*" maxlength="6" autocomplete="off" class="h-11 w-40 rounded-xl border border-slate-300 px-3 tracking-widest" />
        <FieldError :message="pinError" />
        <p class="mt-2 text-sm text-slate-500">También se desbloquea su cuenta si estaba bloqueada.</p>
      </form>
      <template #footer>
        <AppButton variant="secondary" @click="resetFor = null">Cancelar</AppButton>
        <AppButton type="submit" form="reset-form" :loading="resetting">Cambiar PIN</AppButton>
      </template>
    </AppModal>

    <CredentialsDialog
      :open="!!credentials"
      :title="credentials?.title ?? ''"
      :username="credentials?.worker.username ?? ''"
      :pin="credentials?.pin ?? ''"
      :phone="credentials?.worker.phone"
      @close="credentials = null"
    />

    <ConfirmDialog
      :open="!!toDeactivate"
      title="Desactivar trabajador"
      :message="`${toDeactivate?.fullName ?? ''} ya no podrá entrar ni recibirá zonas nuevas. Su historial se conserva y puedes reactivarlo cuando quieras.`"
      confirm-label="Desactivar"
      danger
      :loading="deactivating"
      @close="toDeactivate = null"
      @confirm="doDeactivate"
    />
  </div>
</template>
