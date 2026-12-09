<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { Ban, Check, Clock, Trash2, ImageOff } from 'lucide-vue-next'
import ActionSheet from '@/components/common/ActionSheet.vue'
import AppButton from '@/components/common/AppButton.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import DifficultyDots from './DifficultyDots.vue'
import type { AssignmentDto, AssignmentStatus, UserDto } from '@/api/types'
import { useBoardStore } from '@/stores/board'
import { useUiStore } from '@/stores/ui'
import { longDate, shortDay, timeLima } from '@/lib/dates'
import { thumbUrl } from '@/lib/photos'

const props = defineProps<{ assignment: AssignmentDto | null }>()
const emit = defineEmits<{ close: [] }>()
const store = useBoardStore()
const ui = useUiStore()

const busy = ref(false)
const note = ref('')
const confirmDelete = ref(false)

// Siempre la versión más reciente desde el store.
const a = computed(() => {
  if (!props.assignment) return null
  for (const d of store.board?.days ?? []) {
    const found = d.assignments.find((x) => x.id === props.assignment!.id)
    if (found) return found
  }
  return props.assignment
})
watch(() => props.assignment?.id, () => (note.value = a.value?.note ?? ''), { immediate: true })

const workerOptions = computed<UserDto[]>(() => {
  const list = [...store.workers]
  const current = a.value?.worker
  if (current && !list.some((w) => w.id === current.id)) {
    list.push({ id: current.id, fullName: current.fullName, color: current.color, username: '', role: 'WORKER', phone: null, active: false })
  }
  return list
})

const days = computed(() =>
  (store.board?.days ?? []).map((d) => ({
    date: d.date,
    taken: d.date !== a.value?.date && d.assignments.some((x) => x.zone.id === a.value?.zone.id),
  })),
)

async function run(fn: () => Promise<unknown>, ok?: string) {
  busy.value = true
  try {
    await fn()
    if (ok) ui.toast(ok, 'success')
  } catch {
    /* toast del cliente */
  } finally {
    busy.value = false
  }
}

function changeWorker(e: Event) {
  if (!a.value) return
  const v = (e.target as HTMLSelectElement).value
  const id = a.value.id
  run(() => store.patch(id, v === '' ? { clearWorker: true } : { workerId: Number(v) }), 'Trabajador actualizado')
}

function moveTo(e: Event) {
  if (!a.value) return
  const date = (e.target as HTMLSelectElement).value
  const id = a.value.id
  run(() => store.patch(id, { date }, { reloadAfter: true }), `Movida al ${longDate(date)}`)
}

function setStatus(status: AssignmentStatus) {
  if (!a.value || a.value.status === status) return
  const id = a.value.id
  run(() => store.patch(id, { status }))
}

function saveNote() {
  if (!a.value) return
  const id = a.value.id
  run(() => store.patch(id, { note: note.value.trim() }), 'Nota guardada')
}

async function doDelete() {
  if (!a.value) return
  const id = a.value.id
  await run(() => store.remove(id), 'Zona quitada del día')
  confirmDelete.value = false
  emit('close')
}

const statusOptions: { value: AssignmentStatus; label: string; icon: typeof Check; cls: string }[] = [
  { value: 'PENDING', label: 'Pendiente', icon: Clock, cls: 'border-slate-500 bg-slate-100 text-slate-800' },
  { value: 'DONE', label: 'Hecho', icon: Check, cls: 'border-emerald-600 bg-emerald-50 text-emerald-800' },
  { value: 'SKIPPED', label: 'No se hizo', icon: Ban, cls: 'border-slate-500 bg-slate-200 text-slate-800' },
]
</script>

<template>
  <ActionSheet :open="!!assignment" :title="a?.zone.name ?? ''" @close="emit('close')">
    <div v-if="a" class="space-y-5">
      <div class="flex items-center gap-3 text-sm text-slate-600">
        <span>{{ longDate(a.date) }}</span>
        <DifficultyDots :value="a.zone.difficulty" />
        <span v-if="a.status === 'DONE' && a.doneAt">· Hecho a las {{ timeLima(a.doneAt) }}</span>
      </div>

      <div>
        <label for="sheet-worker" class="mb-1 block text-sm font-medium">Trabajador</label>
        <select
          id="sheet-worker"
          class="h-11 w-full rounded-xl border border-slate-300 bg-white px-3"
          :value="a.worker?.id ?? ''"
          :disabled="busy"
          @change="changeWorker"
        >
          <option value="">Sin asignar</option>
          <option v-for="w in workerOptions" :key="w.id" :value="w.id">{{ w.fullName }}{{ w.active ? '' : ' (inactivo)' }}</option>
        </select>
      </div>

      <div>
        <label for="sheet-day" class="mb-1 block text-sm font-medium">Mover a otro día</label>
        <select id="sheet-day" class="h-11 w-full rounded-xl border border-slate-300 bg-white px-3" :value="a.date" :disabled="busy" @change="moveTo">
          <option v-for="d in days" :key="d.date" :value="d.date" :disabled="d.taken">
            {{ shortDay(d.date) }}{{ d.taken ? ' (ya tiene esta zona)' : '' }}
          </option>
        </select>
      </div>

      <fieldset>
        <legend class="mb-1 text-sm font-medium">Estado</legend>
        <div class="grid grid-cols-3 gap-2">
          <button
            v-for="s in statusOptions"
            :key="s.value"
            class="flex h-14 flex-col items-center justify-center gap-0.5 rounded-xl border-2 text-sm font-medium"
            :class="a.status === s.value ? s.cls : 'border-slate-200 text-slate-600 hover:bg-slate-50'"
            :aria-pressed="a.status === s.value"
            :disabled="busy"
            @click="setStatus(s.value)"
          >
            <component :is="s.icon" class="size-5" aria-hidden="true" />
            {{ s.label }}
          </button>
        </div>
      </fieldset>

      <div>
        <label for="sheet-note" class="mb-1 block text-sm font-medium">Nota</label>
        <textarea id="sheet-note" v-model="note" rows="2" maxlength="300" class="w-full rounded-xl border border-slate-300 px-3 py-2" />
        <AppButton v-if="note.trim() !== (a.note ?? '')" class="mt-2" size="sm" variant="secondary" :loading="busy" @click="saveNote">
          Guardar nota
        </AppButton>
      </div>

      <a v-if="a.photoUrl" :href="a.photoUrl" target="_blank" rel="noopener" class="block overflow-hidden rounded-xl border border-slate-200">
        <img :src="thumbUrl(a.photoUrl, 640)" alt="Foto que subió el trabajador" class="max-h-72 w-full object-cover" />
        <span class="block px-3 py-1.5 text-xs text-slate-500">Toca para ver la foto completa</span>
      </a>
      <p v-else-if="a.photoExpired" class="flex items-center gap-2 rounded-xl bg-slate-50 px-3 py-2 text-sm text-slate-500">
        <ImageOff class="size-4 shrink-0" aria-hidden="true" /> La foto se borró automáticamente (más de 3 meses).
      </p>

      <div v-if="a.checklist.length">
        <p class="mb-1 text-sm font-medium">Checklist ({{ a.checklist.filter((c) => c.done).length }}/{{ a.checklist.length }})</p>
        <ul class="space-y-1 text-sm">
          <li v-for="c in a.checklist" :key="c.id" class="flex items-center gap-2" :class="c.done ? 'text-slate-800' : 'text-slate-500'">
            <Check v-if="c.done" class="size-4 text-emerald-600" aria-label="Revisado" />
            <span v-else class="mx-1.5 size-1.5 rounded-full bg-slate-400" aria-label="Sin revisar" />
            {{ c.text }}
          </li>
        </ul>
      </div>

      <AppButton variant="ghost" class="!text-red-700" :disabled="busy" @click="confirmDelete = true">
        <Trash2 class="size-5" aria-hidden="true" /> Quitar del día
      </AppButton>
    </div>
  </ActionSheet>

  <ConfirmDialog
    :open="confirmDelete"
    title="Quitar zona"
    :message="`¿Quitar ${a?.zone.name ?? 'esta zona'} de este día?`"
    confirm-label="Quitar"
    danger
    :loading="busy"
    @close="confirmDelete = false"
    @confirm="doDelete"
  />
</template>
