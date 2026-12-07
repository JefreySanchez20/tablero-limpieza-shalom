<script setup lang="ts">
import { computed } from 'vue'
import { Copy, MessageCircle } from 'lucide-vue-next'
import AppModal from '@/components/common/AppModal.vue'
import AppButton from '@/components/common/AppButton.vue'
import { copyText } from '@/lib/clipboard'
import { useUiStore } from '@/stores/ui'

const props = defineProps<{ open: boolean; title: string; username: string; pin: string; phone?: string | null }>()
const emit = defineEmits<{ close: [] }>()
const ui = useUiStore()

const message = computed(() => `Tu usuario es ${props.username} y tu PIN es ${props.pin}. Entra a ${window.location.origin}`)

async function copy() {
  if (await copyText(message.value)) ui.toast('Mensaje copiado', 'success')
}

const waLink = computed(() => {
  const digits = (props.phone ?? '').replace(/\D/g, '')
  const phone = digits.length === 9 ? `51${digits}` : digits
  return `https://wa.me/${phone}?text=${encodeURIComponent(message.value)}`
})
</script>

<template>
  <AppModal :open="open" :title="title" @close="emit('close')">
    <p class="mb-3 text-slate-600">Envíale estos datos para que entre:</p>
    <div class="rounded-xl bg-slate-100 p-4 text-slate-800">{{ message }}</div>
    <div class="mt-4 flex flex-wrap gap-2">
      <AppButton variant="secondary" @click="copy"><Copy class="size-5" aria-hidden="true" /> Copiar mensaje para WhatsApp</AppButton>
      <a :href="waLink" target="_blank" rel="noopener" class="inline-flex h-11 items-center gap-2 rounded-xl bg-emerald-600 px-4 font-semibold text-white hover:bg-emerald-700">
        <MessageCircle class="size-5" aria-hidden="true" /> Abrir WhatsApp
      </a>
    </div>
    <template #footer>
      <AppButton @click="emit('close')">Listo</AppButton>
    </template>
  </AppModal>
</template>
