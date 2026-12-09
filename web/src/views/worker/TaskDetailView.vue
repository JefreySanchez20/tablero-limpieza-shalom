<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, Check } from 'lucide-vue-next'
import AppButton from '@/components/common/AppButton.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ChecklistItem from '@/components/worker/ChecklistItem.vue'
import PhotoInput from '@/components/worker/PhotoInput.vue'
import { useTodayStore } from '@/stores/today'
import { useUiStore } from '@/stores/ui'
import { timeLima } from '@/lib/dates'

const route = useRoute()
const router = useRouter()
const today = useTodayStore()
const ui = useUiStore()

const id = computed(() => Number(route.params.id))
const task = computed(() => today.items.find((a) => a.id === id.value))
const busy = computed(() => today.busyIds.has(id.value))
const checkedCount = computed(() => task.value?.checklist.filter((c) => c.done).length ?? 0)
/** Solo se puede editar lo pendiente (lo hecho se reabre con "Deshacer"). */
const editable = computed(() => task.value?.status === 'PENDING' && !today.fromCache)

async function toggleItem(itemId: number) {
  if (!task.value) return
  try {
    await today.toggleChecklist(task.value.id, itemId)
  } catch {
    /* el cliente ya mostró el error y se revirtió */
  }
}

const note = ref('')
const savingNote = ref(false)
watch(task, (t) => (note.value = t?.note ?? ''), { immediate: true })
const noteChanged = computed(() => (task.value?.note ?? '') !== note.value.trim())

onMounted(() => {
  if (!today.loaded) today.load()
})

async function setStatus(status: 'DONE' | 'PENDING') {
  if (!task.value) return
  try {
    await today.patch(task.value.id, { status })
    if (status === 'DONE') {
      ui.toast('¡Bien hecho!', 'success')
      router.push('/hoy')
    }
  } catch {
    /* el cliente ya mostró el error */
  }
}

async function saveNote() {
  if (!task.value) return
  savingNote.value = true
  try {
    await today.patch(task.value.id, { note: note.value.trim() })
    ui.toast('Nota guardada', 'success')
  } catch {
    /* toast del cliente */
  } finally {
    savingNote.value = false
  }
}
</script>

<template>
  <div class="px-4 pt-4 pb-36 pt-safe">
    <button class="mb-3 flex h-12 items-center gap-2 font-medium text-brand-700" @click="router.push('/hoy')">
      <ArrowLeft class="size-6" aria-hidden="true" /> Volver
    </button>

    <div v-if="!today.loaded" class="space-y-3" aria-busy="true">
      <div class="skeleton h-10 w-2/3" />
      <div class="skeleton h-24" />
    </div>
    <EmptyState v-else-if="!task" title="No encontramos esta tarea" text="Puede que ya no te toque hoy." />

    <template v-else>
      <h1 class="text-3xl font-bold">{{ task.zone.name }}</h1>

      <section v-if="task.checklist.length" class="mt-5">
        <div class="mb-2 flex items-baseline justify-between">
          <h2 class="text-lg font-semibold">Qué revisar</h2>
          <span class="text-slate-500">{{ checkedCount }} de {{ task.checklist.length }}</span>
        </div>
        <ul class="divide-y divide-slate-100 overflow-hidden rounded-2xl border border-slate-200 bg-white">
          <li v-for="item in task.checklist" :key="item.id">
            <ChecklistItem :text="item.text" :done="item.done" :disabled="!editable" @toggle="toggleItem(item.id)" />
          </li>
        </ul>
      </section>

      <PhotoInput class="mt-5" :assignment-id="task.id" :photo-url="task.photoUrl" :disabled="task.status === 'SKIPPED' || today.fromCache" />

      <section class="mt-5">
        <label for="note" class="mb-2 block text-lg font-semibold">Nota (opcional)</label>
        <textarea
          id="note"
          v-model="note"
          rows="2"
          maxlength="300"
          placeholder="Ej.: Faltó papel higiénico"
          class="w-full rounded-xl border border-slate-300 bg-white px-4 py-3"
        />
        <AppButton v-if="noteChanged" class="mt-2" variant="secondary" :loading="savingNote" @click="saveNote">Guardar nota</AppButton>
      </section>

      <div class="fixed inset-x-0 bottom-16 z-30 border-t border-slate-200 bg-white p-4 pb-safe">
        <div class="mx-auto max-w-lg">
          <template v-if="task.status === 'PENDING'">
            <p v-if="!task.photoUrl" class="mb-2 text-center font-medium text-amber-700">Toma la foto para poder marcar como hecho</p>
            <AppButton
              size="lg"
              block
              :loading="busy"
              :disabled="!task.photoUrl"
              class="!h-16 !bg-emerald-600 !text-xl disabled:!bg-slate-300 disabled:!text-slate-600"
              @click="setStatus('DONE')"
            >
              <Check class="size-7" aria-hidden="true" /> Marcar como hecho
            </AppButton>
          </template>
          <div v-else-if="task.status === 'DONE'" class="flex items-center justify-between gap-3">
            <p class="text-lg font-semibold text-emerald-700">Hecho a las {{ task.doneAt ? timeLima(task.doneAt) : '' }}</p>
            <AppButton variant="secondary" size="lg" :loading="busy" @click="setStatus('PENDING')">Deshacer</AppButton>
          </div>
          <p v-else class="text-center text-lg font-medium text-slate-500">Tu jefe marcó esta zona como "no se hizo".</p>
        </div>
      </div>
    </template>
  </div>
</template>
