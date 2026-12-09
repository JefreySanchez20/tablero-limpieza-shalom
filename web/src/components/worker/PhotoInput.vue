<script setup lang="ts">
import { ref } from 'vue'
import { Camera, RefreshCw } from 'lucide-vue-next'
import type { ApiError } from '@/api/types'
import { compressPhoto } from '@/lib/photos'
import { useTodayStore } from '@/stores/today'
import { useUiStore } from '@/stores/ui'

const props = defineProps<{ assignmentId: number; photoUrl: string | null; disabled?: boolean }>()
const today = useTodayStore()
const ui = useUiStore()

const input = ref<HTMLInputElement | null>(null)
const stage = ref<'idle' | 'compressing' | 'uploading'>('idle')
const progress = ref(0)
const preview = ref<string | null>(null)

async function onPick(e: Event) {
  const file = (e.target as HTMLInputElement).files?.[0]
  ;(e.target as HTMLInputElement).value = '' // permite elegir la misma foto otra vez
  if (!file) return
  stage.value = 'compressing'
  progress.value = 0
  try {
    const small = await compressPhoto(file)
    preview.value = URL.createObjectURL(small)
    stage.value = 'uploading'
    await today.uploadPhoto(props.assignmentId, small, 'foto.jpg', (p) => (progress.value = p))
    ui.toast('Foto guardada', 'success')
  } catch (err) {
    ui.toast((err as ApiError).message ?? 'No se pudo subir la foto', 'error')
  } finally {
    if (preview.value) URL.revokeObjectURL(preview.value)
    preview.value = null
    stage.value = 'idle'
  }
}
</script>

<template>
  <section>
    <h2 class="mb-2 text-lg font-semibold">Foto <span class="font-normal text-slate-500">(obligatoria)</span></h2>
    <div v-if="photoUrl || preview" class="relative mb-3 overflow-hidden rounded-2xl border border-slate-200 bg-slate-100">
      <img :src="preview ?? photoUrl ?? ''" alt="Foto de la zona limpia" class="max-h-80 w-full object-cover" />
      <div v-if="stage !== 'idle'" class="absolute inset-0 flex flex-col items-center justify-center gap-3 bg-black/50 px-8 text-white" role="status">
        <p class="font-semibold">{{ stage === 'compressing' ? 'Preparando foto…' : `Subiendo… ${progress}%` }}</p>
        <div class="h-3 w-full overflow-hidden rounded-full bg-white/30">
          <div class="h-full bg-white transition-all" :style="{ width: (stage === 'compressing' ? 5 : progress) + '%' }" />
        </div>
      </div>
    </div>
    <input ref="input" type="file" accept="image/*" capture="environment" class="sr-only" tabindex="-1" aria-hidden="true" @change="onPick" />
    <button
      type="button"
      class="press flex h-14 w-full items-center justify-center gap-2 rounded-xl border-2 border-dashed border-slate-300 bg-white text-lg font-semibold text-slate-700 active:bg-slate-100 disabled:opacity-60"
      :disabled="disabled || stage !== 'idle'"
      @click="input?.click()"
    >
      <template v-if="stage !== 'idle' && !photoUrl && !preview">Preparando foto…</template>
      <template v-else-if="photoUrl">
        <RefreshCw class="size-6" aria-hidden="true" /> Cambiar foto
      </template>
      <template v-else>
        <Camera class="size-6" aria-hidden="true" /> Tomar foto
      </template>
    </button>
  </section>
</template>
