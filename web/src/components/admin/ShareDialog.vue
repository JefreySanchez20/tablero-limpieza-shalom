<script setup lang="ts">
import { ref, watch } from 'vue'
import { Copy, MessageCircle } from 'lucide-vue-next'
import AppModal from '@/components/common/AppModal.vue'
import AppButton from '@/components/common/AppButton.vue'
import { adminApi } from '@/api/admin'
import { copyText } from '@/lib/clipboard'
import { shortDay } from '@/lib/dates'
import { useUiStore } from '@/stores/ui'

const props = defineProps<{ open: boolean; days: string[]; initialDay: string }>()
const emit = defineEmits<{ close: [] }>()
const ui = useUiStore()

const day = ref(props.initialDay)
const text = ref('')
const loading = ref(false)
let seq = 0

async function load() {
  const mine = ++seq
  loading.value = true
  try {
    const t = await adminApi.whatsapp(day.value)
    if (mine === seq) text.value = t
  } catch {
    if (mine === seq) text.value = ''
  } finally {
    if (mine === seq) loading.value = false
  }
}

watch(() => props.open, (o) => {
  if (!o) return
  day.value = props.days.includes(props.initialDay) ? props.initialDay : props.days[0]
  load()
})
watch(day, () => props.open && load())

async function copy() {
  if (await copyText(text.value)) ui.toast('Texto copiado', 'success')
}
</script>

<template>
  <AppModal :open="open" title="Compartir por WhatsApp" @close="emit('close')">
    <div class="mb-3 flex gap-1.5 overflow-x-auto pb-1" role="radiogroup" aria-label="Día">
      <button
        v-for="d in days"
        :key="d"
        role="radio"
        :aria-checked="d === day"
        class="shrink-0 rounded-full border px-3 py-1.5 text-sm font-medium"
        :class="d === day ? 'border-brand-600 bg-brand-600 text-white' : 'border-slate-300 text-slate-700'"
        @click="day = d"
      >
        {{ shortDay(d) }}
      </button>
    </div>
    <div v-if="loading" class="skeleton h-40" aria-busy="true" />
    <pre v-else class="rounded-xl bg-slate-100 p-4 font-sans text-sm whitespace-pre-wrap text-slate-800">{{ text }}</pre>
    <template #footer>
      <AppButton variant="secondary" :disabled="!text || loading" @click="copy"><Copy class="size-5" aria-hidden="true" /> Copiar</AppButton>
      <a
        :href="`https://wa.me/?text=${encodeURIComponent(text)}`"
        target="_blank"
        rel="noopener"
        class="inline-flex h-11 items-center gap-2 rounded-xl bg-emerald-600 px-4 font-semibold text-white hover:bg-emerald-700"
        :class="(!text || loading) && 'pointer-events-none opacity-50'"
      >
        <MessageCircle class="size-5" aria-hidden="true" /> Abrir WhatsApp
      </a>
    </template>
  </AppModal>
</template>
