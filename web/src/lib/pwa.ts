import { ref } from 'vue'
import { getItem, setItem } from './storage'
import { authApi } from '@/api/auth'
import { meApi } from '@/api/me'

interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>
}

const DISMISS_KEY = 'tl_install_dismissed_at'
const DISMISS_DAYS = 7

let deferred: BeforeInstallPromptEvent | null = null
/** true si Chrome ofrece instalar (Android / escritorio). */
export const canInstall = ref(false)

export function isStandalone(): boolean {
  return (
    window.matchMedia?.('(display-mode: standalone)').matches ||
    (navigator as Navigator & { standalone?: boolean }).standalone === true
  )
}

export function isIos(): boolean {
  return /iphone|ipad|ipod/i.test(navigator.userAgent) ||
    (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1)
}

/** Llamar una sola vez al arrancar: el evento llega muy pronto. */
export function initPwa() {
  window.addEventListener('beforeinstallprompt', (e) => {
    e.preventDefault()
    deferred = e as BeforeInstallPromptEvent
    canInstall.value = !isStandalone()
  })
  window.addEventListener('appinstalled', () => {
    deferred = null
    canInstall.value = false
  })
}

export async function promptInstall(): Promise<boolean> {
  if (!deferred) return false
  await deferred.prompt()
  const { outcome } = await deferred.userChoice
  deferred = null
  canInstall.value = false
  return outcome === 'accepted'
}

export function installBannerDismissedRecently(): boolean {
  const at = Number(getItem(DISMISS_KEY) ?? 0)
  return Date.now() - at < DISMISS_DAYS * 24 * 60 * 60 * 1000
}

export function dismissInstallBanner() {
  setItem(DISMISS_KEY, String(Date.now()))
}

// ---------- Notificaciones (Fase 3) ----------

export type PushState = 'unsupported' | 'needs-install' | 'denied' | 'off' | 'on'

export function pushSupported(): boolean {
  return 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window
}

async function registration(): Promise<ServiceWorkerRegistration | null> {
  if (!('serviceWorker' in navigator)) return null
  return (await navigator.serviceWorker.getRegistration()) ?? null
}

export async function pushState(): Promise<PushState> {
  // En iPhone, Web Push solo existe si la app está instalada en la pantalla de inicio (iOS 16.4+).
  if (!pushSupported()) return isIos() && !isStandalone() ? 'needs-install' : 'unsupported'
  if (Notification.permission === 'denied') return 'denied'
  const reg = await registration()
  const sub = await reg?.pushManager.getSubscription()
  return sub && Notification.permission === 'granted' ? 'on' : 'off'
}

function base64UrlToUint8Array(base64Url: string): Uint8Array<ArrayBuffer> {
  const padding = '='.repeat((4 - (base64Url.length % 4)) % 4)
  const raw = atob((base64Url + padding).replace(/-/g, '+').replace(/_/g, '/'))
  const out = new Uint8Array(new ArrayBuffer(raw.length))
  for (let i = 0; i < raw.length; i++) out[i] = raw.charCodeAt(i)
  return out
}

/** Solo desde un botón: pide permiso, se suscribe y registra la suscripción en el backend. */
export async function enablePush(): Promise<PushState> {
  if (!pushSupported()) return pushState()
  const permission = await Notification.requestPermission()
  if (permission !== 'granted') return permission === 'denied' ? 'denied' : 'off'
  const reg = (await registration()) ?? (await navigator.serviceWorker.ready)
  const publicKey = await authApi.pushPublicKey()
  let sub = await reg.pushManager.getSubscription()
  if (!sub) {
    sub = await reg.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: base64UrlToUint8Array(publicKey) })
  }
  const json = sub.toJSON() as { endpoint: string; keys: { p256dh: string; auth: string } }
  await meApi.subscribePush({ endpoint: json.endpoint, keys: json.keys })
  return 'on'
}

/** Al desactivar o cerrar sesión. Nunca lanza. */
export async function disablePush(): Promise<void> {
  try {
    const reg = await registration()
    const sub = await reg?.pushManager.getSubscription()
    if (!sub) return
    const endpoint = sub.endpoint
    await sub.unsubscribe().catch(() => {})
    await meApi.unsubscribePush(endpoint).catch(() => {})
  } catch {
    /* ignorar */
  }
}
