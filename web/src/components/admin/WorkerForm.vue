<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { Check } from 'lucide-vue-next'
import AppModal from '@/components/common/AppModal.vue'
import AppButton from '@/components/common/AppButton.vue'
import FieldError from '@/components/common/FieldError.vue'
import type { ApiError, UserDto } from '@/api/types'
import { adminApi } from '@/api/admin'
import { PALETTE } from '@/lib/palette'


const props = defineProps<{ open: boolean; worker: UserDto | null }>()
const emit = defineEmits<{ close: []; saved: [worker: UserDto, pin?: string] }>()

const form = reactive({ fullName: '', username: '', phone: '', color: PALETTE[0], pin: '', active: true })
const errors = ref<Record<string, string>>({})
const generalError = ref<string | null>(null)
const saving = ref(false)

watch(
  () => props.open,
  (open) => {
    if (!open) return
    const w = props.worker
    form.fullName = w?.fullName ?? ''
    form.username = w?.username ?? ''
    form.phone = w?.phone ?? ''
    form.color = w?.color ?? PALETTE[0]
    form.pin = ''
    form.active = w?.active ?? true
    errors.value = {}
    generalError.value = null
  },
  { immediate: true },
)

/** Sugiere el usuario a partir del nombre (solo al crear). */
function suggestUsername() {
  if (props.worker || form.username) return
  form.username = form.fullName
    .trim()
    .split(/\s+/)[0]
    ?.normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9._]/g, '') ?? ''
}

async function save() {
  errors.value = {}
  generalError.value = null
  if (!form.fullName.trim()) errors.value.fullName = 'Requerido'
  if (!props.worker) {
    if (!/^[a-z0-9._]{3,30}$/.test(form.username.trim().toLowerCase())) errors.value.username = 'De 3 a 30 letras, números, punto o guion bajo'
    if (!/^\d{4,6}$/.test(form.pin)) errors.value.pin = 'El PIN debe tener de 4 a 6 números'
  }
  if (Object.keys(errors.value).length) return

  saving.value = true
  try {
    if (props.worker) {
      const saved = await adminApi.updateWorker(props.worker.id, {
        fullName: form.fullName.trim(),
        phone: form.phone.trim() || null,
        color: form.color,
        active: form.active,
      })
      emit('saved', saved)
    } else {
      const saved = await adminApi.createWorker({
        username: form.username.trim().toLowerCase(),
        fullName: form.fullName.trim(),
        phone: form.phone.trim() || null,
        color: form.color,
        pin: form.pin,
      })
      emit('saved', saved, form.pin)
    }
  } catch (e) {
    const err = e as ApiError
    errors.value = err.fields ?? {}
    generalError.value = err.message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <AppModal :open="open" :title="worker ? 'Editar trabajador' : 'Nuevo trabajador'" @close="emit('close')">
    <form id="worker-form" class="space-y-4" @submit.prevent="save">
      <div>
        <label for="w-name" class="mb-1 block font-medium">Nombre completo</label>
        <input id="w-name" v-model="form.fullName" maxlength="100" class="h-11 w-full rounded-xl border border-slate-300 px-3" @blur="suggestUsername" />
        <FieldError :message="errors.fullName" />
      </div>
      <div>
        <label for="w-user" class="mb-1 block font-medium">Usuario</label>
        <input
          id="w-user"
          v-model="form.username"
          :disabled="!!worker"
          autocapitalize="none"
          autocorrect="off"
          spellcheck="false"
          maxlength="30"
          class="h-11 w-full rounded-xl border border-slate-300 px-3 disabled:bg-slate-100 disabled:text-slate-500"
        />
        <FieldError :message="errors.username" />
      </div>
      <div>
        <label for="w-phone" class="mb-1 block font-medium">Celular <span class="font-normal text-slate-500">(opcional)</span></label>
        <input id="w-phone" v-model="form.phone" type="tel" inputmode="tel" maxlength="20" class="h-11 w-full rounded-xl border border-slate-300 px-3" />
        <FieldError :message="errors.phone" />
      </div>
      <fieldset>
        <legend class="mb-1 font-medium">Color</legend>
        <div class="flex flex-wrap gap-2">
          <button
            v-for="c in PALETTE"
            :key="c"
            type="button"
            class="flex size-10 items-center justify-center rounded-full ring-offset-2"
            :class="form.color.toUpperCase() === c && 'ring-2 ring-slate-900'"
            :style="{ background: c }"
            :aria-label="`Color ${c}`"
            :aria-pressed="form.color.toUpperCase() === c"
            @click="form.color = c"
          >
            <Check v-if="form.color.toUpperCase() === c" class="size-5 text-white" aria-hidden="true" />
          </button>
        </div>
      </fieldset>
      <div v-if="!worker">
        <label for="w-pin" class="mb-1 block font-medium">PIN (4 a 6 números)</label>
        <input id="w-pin" v-model="form.pin" inputmode="numeric" pattern="[0-9]*" maxlength="6" autocomplete="off" class="h-11 w-40 rounded-xl border border-slate-300 px-3 tracking-widest" />
        <FieldError :message="errors.pin" />
      </div>
      <label v-else class="flex items-center justify-between gap-3">
        <span class="font-medium">Trabajador activo</span>
        <input v-model="form.active" type="checkbox" class="size-6 accent-brand-600" />
      </label>
      <p v-if="generalError" class="font-medium text-red-700" role="alert">{{ generalError }}</p>
    </form>
    <template #footer>
      <AppButton variant="secondary" @click="emit('close')">Cancelar</AppButton>
      <AppButton type="submit" form="worker-form" :loading="saving">Guardar</AppButton>
    </template>
  </AppModal>
</template>
