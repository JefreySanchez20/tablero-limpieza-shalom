<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { CalendarOff, Trash2 } from 'lucide-vue-next'
import AppButton from '@/components/common/AppButton.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ErrorState from '@/components/common/ErrorState.vue'
import FieldError from '@/components/common/FieldError.vue'
import WorkerChip from '@/components/admin/WorkerChip.vue'
import type { AbsenceDto, ApiError, UserDto } from '@/api/types'
import { adminApi } from '@/api/admin'
import { useUiStore } from '@/stores/ui'
import { addDays, longDate, todayLima } from '@/lib/dates'

const ui = useUiStore()
const RANGE_DAYS = 90

const workers = ref<UserDto[]>([])
const absences = ref<AbsenceDto[]>([])
const loading = ref(true)
const error = ref<string | null>(null)

const form = reactive({ workerId: '' as number | '', date: todayLima(), reason: '', reassign: true })
const errors = ref<Record<string, string>>({})
const saving = ref(false)

const toDelete = ref<AbsenceDto | null>(null)
const deleting = ref(false)

const colorOf = computed(() => new Map(workers.value.map((w) => [w.id, w.color])))

async function load() {
  loading.value = true
  error.value = null
  try {
    const today = todayLima()
    const [w, a] = await Promise.all([adminApi.workers(), adminApi.absences(today, addDays(today, RANGE_DAYS))])
    workers.value = w
    absences.value = a
  } catch (e) {
    error.value = (e as { message?: string }).message ?? 'Error'
  } finally {
    loading.value = false
  }
}
onMounted(load)

async function save() {
  errors.value = {}
  if (form.workerId === '') errors.value.workerId = 'Elige un trabajador'
  if (!form.date) errors.value.date = 'Elige la fecha'
  if (Object.keys(errors.value).length) return
  saving.value = true
  try {
    await adminApi.createAbsence({
      workerId: Number(form.workerId),
      date: form.date,
      reason: form.reason.trim() || null,
      reassign: form.reassign,
    })
    ui.toast(form.reassign ? 'Ausencia guardada y zonas reasignadas' : 'Ausencia guardada', 'success')
    form.reason = ''
    load()
  } catch (e) {
    const err = e as ApiError
    errors.value = err.fields ?? { general: err.message }
  } finally {
    saving.value = false
  }
}

async function doDelete() {
  if (!toDelete.value) return
  deleting.value = true
  try {
    await adminApi.deleteAbsence(toDelete.value.id)
    ui.toast('Ausencia eliminada', 'success')
    toDelete.value = null
    load()
  } catch {
    /* toast */
  } finally {
    deleting.value = false
  }
}
</script>

<template>
  <div class="mx-auto w-full max-w-3xl space-y-6 px-4 py-4">
    <h1 class="text-xl font-bold">Ausencias</h1>

    <form class="space-y-4 rounded-2xl border border-slate-200 p-4" @submit.prevent="save">
      <h2 class="font-semibold">Registrar una falta</h2>
      <div class="grid gap-4 sm:grid-cols-2">
        <div>
          <label for="ab-worker" class="mb-1 block text-sm font-medium">Trabajador</label>
          <select id="ab-worker" v-model="form.workerId" class="h-11 w-full rounded-xl border border-slate-300 bg-white px-3">
            <option value="" disabled>Elige…</option>
            <option v-for="w in workers" :key="w.id" :value="w.id">{{ w.fullName }}</option>
          </select>
          <FieldError :message="errors.workerId" />
        </div>
        <div>
          <label for="ab-date" class="mb-1 block text-sm font-medium">Fecha</label>
          <input id="ab-date" v-model="form.date" type="date" class="h-11 w-full rounded-xl border border-slate-300 bg-white px-3" />
          <FieldError :message="errors.date" />
        </div>
      </div>
      <div>
        <label for="ab-reason" class="mb-1 block text-sm font-medium">Motivo <span class="font-normal text-slate-500">(opcional)</span></label>
        <input id="ab-reason" v-model="form.reason" maxlength="150" placeholder="Ej.: Descanso médico" class="h-11 w-full rounded-xl border border-slate-300 px-3" />
        <FieldError :message="errors.reason" />
      </div>
      <label class="flex items-start gap-3">
        <input v-model="form.reassign" type="checkbox" class="mt-0.5 size-5 accent-brand-600" />
        <span>
          <span class="font-medium">Reasignar sus zonas automáticamente</span>
          <span class="block text-sm text-slate-500">Sus zonas pendientes de ese día pasan a los demás. Si no lo marcas, quedan “Sin asignar”.</span>
        </span>
      </label>
      <FieldError :message="errors.general" />
      <AppButton type="submit" :loading="saving">Guardar ausencia</AppButton>
    </form>

    <section>
      <h2 class="mb-2 font-semibold">Próximas ausencias</h2>
      <div v-if="loading && !absences.length" class="space-y-2" aria-busy="true">
        <div v-for="i in 3" :key="i" class="skeleton h-14" />
      </div>
      <ErrorState v-else-if="error" :message="error" @retry="load" />
      <EmptyState v-else-if="!absences.length" :icon="CalendarOff" title="No hay ausencias registradas" text="Aquí verás las faltas de los próximos días." />
      <ul v-else class="divide-y divide-slate-100 rounded-2xl border border-slate-200 bg-white">
        <li v-for="a in absences" :key="a.id" class="flex items-center gap-3 px-4 py-3">
          <div class="min-w-0 flex-1">
            <p class="font-medium">{{ longDate(a.date) }}</p>
            <div class="mt-1 flex flex-wrap items-center gap-2 text-sm text-slate-500">
              <WorkerChip :name="a.workerName" :color="colorOf.get(a.workerId) ?? '#94A3B8'" small />
              <span v-if="a.reason">{{ a.reason }}</span>
            </div>
          </div>
          <button class="rounded-lg p-2 text-red-600 hover:bg-red-50" :aria-label="`Eliminar ausencia de ${a.workerName}`" @click="toDelete = a">
            <Trash2 class="size-5" />
          </button>
        </li>
      </ul>
    </section>

    <ConfirmDialog
      :open="!!toDelete"
      title="Eliminar ausencia"
      :message="`¿Eliminar la ausencia de ${toDelete?.workerName ?? ''}? Las zonas que ya se reasignaron no vuelven solas: si hace falta, muévelas en el tablero.`"
      confirm-label="Eliminar"
      danger
      :loading="deleting"
      @close="toDelete = null"
      @confirm="doDelete"
    />
  </div>
</template>
