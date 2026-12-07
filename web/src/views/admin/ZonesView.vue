<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { VueDraggable } from 'vue-draggable-plus'
import { GripVertical, MapPin, Pencil, Plus, Trash2 } from 'lucide-vue-next'
import AppButton from '@/components/common/AppButton.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ErrorState from '@/components/common/ErrorState.vue'
import DifficultyDots from '@/components/admin/DifficultyDots.vue'
import ZoneForm from '@/components/admin/ZoneForm.vue'
import type { ZoneDto, ZoneRequest } from '@/api/types'
import { adminApi } from '@/api/admin'
import { useUiStore } from '@/stores/ui'
import { DAY_LETTERS } from '@/lib/dates'

const ui = useUiStore()
const zones = ref<ZoneDto[]>([])
const loading = ref(true)
const error = ref<string | null>(null)
const showInactive = ref(false)

const formOpen = ref(false)
const editing = ref<ZoneDto | null>(null)
const toDelete = ref<ZoneDto | null>(null)
const deleting = ref(false)

const nextSortOrder = computed(() => zones.value.reduce((m, z) => Math.max(m, z.sortOrder), -1) + 1)

async function load() {
  loading.value = true
  error.value = null
  try {
    zones.value = await adminApi.zones(showInactive.value)
  } catch (e) {
    error.value = (e as { message?: string }).message ?? 'Error'
  } finally {
    loading.value = false
  }
}
onMounted(load)

function toRequest(z: ZoneDto, patch: Partial<ZoneRequest> = {}): ZoneRequest {
  return {
    name: z.name,
    description: z.description,
    difficulty: z.difficulty,
    daysOfWeek: z.daysOfWeek,
    active: z.active,
    sortOrder: z.sortOrder,
    checklist: z.checklist.map((c) => ({ id: c.id, text: c.text })),
    ...patch,
  }
}

function openNew() {
  editing.value = null
  formOpen.value = true
}
function openEdit(z: ZoneDto) {
  editing.value = z
  formOpen.value = true
}
function onSaved() {
  formOpen.value = false
  ui.toast(editing.value ? 'Zona actualizada' : 'Zona creada', 'success')
  load()
}

async function toggleActive(z: ZoneDto) {
  try {
    const saved = await adminApi.updateZone(z.id, toRequest(z, { active: !z.active }), false)
    Object.assign(z, saved)
    if (!showInactive.value && !saved.active) zones.value = zones.value.filter((x) => x.id !== z.id)
  } catch {
    /* toast */
  }
}

/** Guarda el nuevo orden: solo las zonas cuyo sortOrder cambió. */
async function onReorder() {
  const changed = zones.value.map((z, i) => ({ z, i })).filter(({ z, i }) => z.sortOrder !== i)
  try {
    await Promise.all(changed.map(({ z, i }) => adminApi.updateZone(z.id, toRequest(z, { sortOrder: i }), false)))
    changed.forEach(({ z, i }) => (z.sortOrder = i))
  } catch {
    load()
  }
}

async function doDelete() {
  if (!toDelete.value) return
  deleting.value = true
  try {
    await adminApi.deleteZone(toDelete.value.id)
    ui.toast('Zona eliminada', 'success')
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
  <div class="mx-auto w-full max-w-3xl px-4 py-4">
    <div class="mb-4 flex items-center justify-between gap-3">
      <h1 class="text-xl font-bold">Zonas</h1>
      <AppButton @click="openNew"><Plus class="size-5" aria-hidden="true" /> Nueva zona</AppButton>
    </div>
    <label class="mb-3 flex items-center gap-2 text-sm text-slate-600">
      <input v-model="showInactive" type="checkbox" class="size-4 accent-brand-600" @change="load" />
      Ver también las desactivadas
    </label>

    <div v-if="loading && !zones.length" class="space-y-2" aria-busy="true">
      <div v-for="i in 4" :key="i" class="skeleton h-16" />
    </div>
    <ErrorState v-else-if="error" :message="error" @retry="load" />
    <EmptyState v-else-if="!zones.length" :icon="MapPin" title="Aún no hay zonas" text="Crea la primera, por ejemplo “Baños” o “Cocina”.">
      <AppButton @click="openNew"><Plus class="size-5" aria-hidden="true" /> Nueva zona</AppButton>
    </EmptyState>

    <VueDraggable
      v-else
      v-model="zones"
      tag="ul"
      handle=".drag-handle"
      :animation="150"
      ghost-class="drag-ghost"
      class="divide-y divide-slate-100 rounded-2xl border border-slate-200 bg-white"
      @end="onReorder"
    >
      <li v-for="z in zones" :key="z.id" class="flex items-center gap-2 px-2 py-3" :class="!z.active && 'opacity-60'">
        <button class="drag-handle cursor-grab touch-none rounded-lg p-2 text-slate-400 hover:bg-slate-100" aria-label="Arrastrar para ordenar">
          <GripVertical class="size-5" />
        </button>
        <div class="min-w-0 flex-1">
          <div class="flex items-center gap-2">
            <p class="truncate font-semibold">{{ z.name }}</p>
            <DifficultyDots :value="z.difficulty" />
          </div>
          <div class="mt-1 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-slate-500">
            <span class="flex gap-0.5" aria-label="Días">
              <span
                v-for="(l, i) in DAY_LETTERS"
                :key="i"
                class="flex size-5 items-center justify-center rounded-full"
                :class="z.daysOfWeek.includes(i + 1) ? 'bg-brand-100 font-semibold text-brand-800' : 'text-slate-300'"
              >{{ l }}</span>
            </span>
            <span v-if="z.checklist.length">{{ z.checklist.length }} ítems</span>
          </div>
        </div>
        <label class="flex items-center gap-1.5 text-xs text-slate-600">
          <input type="checkbox" class="size-5 accent-brand-600" :checked="z.active" :aria-label="`${z.name} activa`" @change="toggleActive(z)" />
          <span class="hidden sm:inline">Activa</span>
        </label>
        <button class="rounded-lg p-2 text-slate-600 hover:bg-slate-100" :aria-label="`Editar ${z.name}`" @click="openEdit(z)">
          <Pencil class="size-5" />
        </button>
        <button class="rounded-lg p-2 text-red-600 hover:bg-red-50" :aria-label="`Eliminar ${z.name}`" @click="toDelete = z">
          <Trash2 class="size-5" />
        </button>
      </li>
    </VueDraggable>

    <ZoneForm :open="formOpen" :zone="editing" :next-sort-order="nextSortOrder" @close="formOpen = false" @saved="onSaved" />
    <ConfirmDialog
      :open="!!toDelete"
      title="Eliminar zona"
      :message="`¿Eliminar “${toDelete?.name}”? Si ya tiene historial en el tablero, solo se desactivará para no perder ese historial.`"
      confirm-label="Eliminar"
      danger
      :loading="deleting"
      @close="toDelete = null"
      @confirm="doDelete"
    />
  </div>
</template>
