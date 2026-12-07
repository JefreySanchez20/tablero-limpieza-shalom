<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ArrowDown, ArrowUp, Plus, X } from 'lucide-vue-next'
import AppModal from '@/components/common/AppModal.vue'
import AppButton from '@/components/common/AppButton.vue'
import FieldError from '@/components/common/FieldError.vue'
import type { ApiError, ZoneDto, ZoneRequest } from '@/api/types'
import { adminApi } from '@/api/admin'
import { DAY_LETTERS } from '@/lib/dates'

const props = defineProps<{ open: boolean; zone: ZoneDto | null; nextSortOrder: number }>()
const emit = defineEmits<{ close: []; saved: [zone: ZoneDto] }>()

const DAY_NAMES = ['Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado', 'Domingo']
const DIFFICULTIES = [
  { value: 1, label: 'Fácil' },
  { value: 2, label: 'Media' },
  { value: 3, label: 'Pesada' },
]

interface Item { key: number; id?: number; text: string }
let keySeq = 1
const form = reactive({ name: '', description: '', difficulty: 2, daysOfWeek: [1, 2, 3, 4, 5, 6] as number[], active: true })
const items = ref<Item[]>([])
const newItem = ref('')
const errors = ref<Record<string, string>>({})
const generalError = ref<string | null>(null)
const saving = ref(false)

watch(
  () => props.open,
  (open) => {
    if (!open) return
    const z = props.zone
    form.name = z?.name ?? ''
    form.description = z?.description ?? ''
    form.difficulty = z?.difficulty ?? 2
    form.daysOfWeek = z ? [...z.daysOfWeek] : [1, 2, 3, 4, 5, 6]
    form.active = z?.active ?? true
    items.value = (z?.checklist ?? []).map((c) => ({ key: keySeq++, id: c.id, text: c.text }))
    newItem.value = ''
    errors.value = {}
    generalError.value = null
  },
  { immediate: true },
)

function toggleDay(d: number) {
  form.daysOfWeek = form.daysOfWeek.includes(d) ? form.daysOfWeek.filter((x) => x !== d) : [...form.daysOfWeek, d].sort()
}

function addItem() {
  const text = newItem.value.trim()
  if (!text) return
  items.value.push({ key: keySeq++, text })
  newItem.value = ''
}

function move(i: number, delta: number) {
  const j = i + delta
  if (j < 0 || j >= items.value.length) return
  const arr = items.value
  ;[arr[i], arr[j]] = [arr[j], arr[i]]
}

async function save() {
  errors.value = {}
  generalError.value = null
  if (!form.name.trim()) errors.value.name = 'Requerido'
  if (!form.daysOfWeek.length) errors.value.daysOfWeek = 'Elige al menos un día'
  if (newItem.value.trim()) addItem()
  if (Object.keys(errors.value).length) return

  const body: ZoneRequest = {
    name: form.name.trim(),
    description: form.description.trim() || null,
    difficulty: form.difficulty,
    daysOfWeek: form.daysOfWeek,
    active: form.active,
    sortOrder: props.zone?.sortOrder ?? props.nextSortOrder,
    checklist: items.value.filter((i) => i.text.trim()).map((i) => ({ id: i.id, text: i.text.trim() })),
  }
  saving.value = true
  try {
    const saved = props.zone ? await adminApi.updateZone(props.zone.id, body) : await adminApi.createZone(body)
    emit('saved', saved)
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
  <AppModal :open="open" :title="zone ? 'Editar zona' : 'Nueva zona'" wide @close="emit('close')">
    <form id="zone-form" class="space-y-5" @submit.prevent="save">
      <div>
        <label for="zone-name" class="mb-1 block font-medium">Nombre</label>
        <input id="zone-name" v-model="form.name" maxlength="80" class="h-11 w-full rounded-xl border border-slate-300 px-3" placeholder="Ej.: Baños" />
        <FieldError :message="errors.name" />
      </div>
      <div>
        <label for="zone-desc" class="mb-1 block font-medium">Descripción <span class="font-normal text-slate-500">(opcional)</span></label>
        <textarea id="zone-desc" v-model="form.description" rows="2" class="w-full rounded-xl border border-slate-300 px-3 py-2" placeholder="Ej.: Baños del primer piso" />
      </div>

      <fieldset>
        <legend class="mb-1 font-medium">Dificultad</legend>
        <div class="grid grid-cols-3 gap-2">
          <button
            v-for="d in DIFFICULTIES"
            :key="d.value"
            type="button"
            class="h-11 rounded-xl border-2 font-medium"
            :class="form.difficulty === d.value ? 'border-brand-600 bg-brand-50 text-brand-800' : 'border-slate-200 text-slate-600'"
            :aria-pressed="form.difficulty === d.value"
            @click="form.difficulty = d.value"
          >
            {{ d.label }}
          </button>
        </div>
        <FieldError :message="errors.difficulty" />
      </fieldset>

      <fieldset>
        <legend class="mb-1 font-medium">Días en que toca</legend>
        <div class="flex gap-1.5">
          <button
            v-for="(letter, i) in DAY_LETTERS"
            :key="i"
            type="button"
            class="size-11 rounded-full border-2 font-semibold"
            :class="form.daysOfWeek.includes(i + 1) ? 'border-brand-600 bg-brand-600 text-white' : 'border-slate-200 text-slate-600'"
            :aria-pressed="form.daysOfWeek.includes(i + 1)"
            :aria-label="DAY_NAMES[i]"
            @click="toggleDay(i + 1)"
          >
            {{ letter }}
          </button>
        </div>
        <FieldError :message="errors.daysOfWeek" />
      </fieldset>

      <fieldset>
        <legend class="mb-1 font-medium">Checklist <span class="font-normal text-slate-500">(opcional)</span></legend>
        <ul v-if="items.length" class="mb-2 space-y-1.5">
          <li v-for="(item, i) in items" :key="item.key" class="flex items-center gap-1">
            <input v-model="item.text" maxlength="150" class="h-10 flex-1 rounded-lg border border-slate-300 px-3" :aria-label="`Ítem ${i + 1}`" />
            <button type="button" class="rounded-lg p-2 text-slate-500 hover:bg-slate-100 disabled:opacity-30" :disabled="i === 0" aria-label="Subir" @click="move(i, -1)">
              <ArrowUp class="size-4" />
            </button>
            <button type="button" class="rounded-lg p-2 text-slate-500 hover:bg-slate-100 disabled:opacity-30" :disabled="i === items.length - 1" aria-label="Bajar" @click="move(i, 1)">
              <ArrowDown class="size-4" />
            </button>
            <button type="button" class="rounded-lg p-2 text-red-600 hover:bg-red-50" aria-label="Quitar ítem" @click="items.splice(i, 1)">
              <X class="size-4" />
            </button>
          </li>
        </ul>
        <div class="flex gap-2">
          <input
            v-model="newItem"
            maxlength="150"
            class="h-10 flex-1 rounded-lg border border-slate-300 px-3"
            placeholder="Ej.: Limpiar espejos"
            aria-label="Nuevo ítem del checklist"
            @keydown.enter.prevent="addItem"
          />
          <AppButton variant="secondary" size="sm" class="!h-10" @click="addItem"><Plus class="size-4" aria-hidden="true" /> Agregar</AppButton>
        </div>
      </fieldset>

      <label v-if="zone" class="flex items-center justify-between gap-3">
        <span class="font-medium">Zona activa</span>
        <input v-model="form.active" type="checkbox" class="size-6 accent-brand-600" />
      </label>

      <p v-if="generalError" class="font-medium text-red-700" role="alert">{{ generalError }}</p>
    </form>
    <template #footer>
      <AppButton variant="secondary" @click="emit('close')">Cancelar</AppButton>
      <AppButton type="submit" form="zone-form" :loading="saving">Guardar</AppButton>
    </template>
  </AppModal>
</template>
