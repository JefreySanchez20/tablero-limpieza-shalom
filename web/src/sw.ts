/// <reference lib="webworker" />
import { cleanupOutdatedCaches, createHandlerBoundToURL, precacheAndRoute } from 'workbox-precaching'
import { NavigationRoute, registerRoute } from 'workbox-routing'
import { NetworkFirst } from 'workbox-strategies'

declare const self: ServiceWorkerGlobalScope & { __WB_MANIFEST: Array<string | { url: string; revision: string | null }> }

const API_CACHE = 'api-me' // mismo nombre que API_CACHE_NAME en stores/auth.ts

// App shell
cleanupOutdatedCaches()
precacheAndRoute(self.__WB_MANIFEST)

// Navegación SPA → index.html
registerRoute(new NavigationRoute(createHandlerBoundToURL('index.html')))

// "Hoy" (y en la Fase 2, "Mi semana"): si no hay señal, se muestra lo último cargado.
// Nunca se cachean /api/admin/** ni el login.
registerRoute(
  ({ url, request }) =>
    request.method === 'GET' && (url.pathname.endsWith('/api/me/today') || url.pathname.endsWith('/api/me/week')),
  new NetworkFirst({
    cacheName: API_CACHE,
    networkTimeoutSeconds: 5,
    plugins: [
      {
        // Marca la respuesta guardada para que la app muestre "Sin conexión, mostrando datos guardados".
        cachedResponseWillBeUsed: async ({ cachedResponse }) => {
          if (!cachedResponse) return cachedResponse
          const headers = new Headers(cachedResponse.headers)
          headers.set('X-From-Cache', '1')
          const body = await cachedResponse.blob()
          return new Response(body, { status: cachedResponse.status, statusText: cachedResponse.statusText, headers })
        },
      },
    ],
  }),
)

// Actualización bajo pedido (UpdatePrompt → updateSW(true)).
self.addEventListener('message', (event) => {
  if (event.data && event.data.type === 'SKIP_WAITING') self.skipWaiting()
})

// ---------- Web Push (Fase 3) ----------

interface PushPayload {
  title?: string
  body?: string
  url?: string
}

self.addEventListener('push', (event) => {
  let data: PushPayload = {}
  try {
    data = event.data?.json() ?? {}
  } catch {
    data = { body: event.data?.text() }
  }
  event.waitUntil(
    self.registration.showNotification(data.title ?? 'Tablero de Limpieza', {
      body: data.body ?? '',
      icon: '/icons/icon-192.png',
      badge: '/icons/icon-192.png',
      lang: 'es-PE',
      data: { url: data.url ?? '/hoy' },
    }),
  )
})

self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  const url = new URL((event.notification.data?.url as string) ?? '/hoy', self.location.origin).href
  event.waitUntil(
    (async () => {
      const all = await self.clients.matchAll({ type: 'window', includeUncontrolled: true })
      for (const c of all) {
        if (new URL(c.url).origin === self.location.origin && 'focus' in c) {
          await c.focus()
          if ('navigate' in c) await (c as WindowClient).navigate(url).catch(() => {})
          return
        }
      }
      await self.clients.openWindow(url)
    })(),
  )
})
