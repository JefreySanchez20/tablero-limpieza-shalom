import axios, { AxiosError, type AxiosResponse, type InternalAxiosRequestConfig } from 'axios'
import type { ApiError } from './types'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'

declare module 'axios' {
  interface AxiosRequestConfig {
    /** No mostrar el toast de error automático (la vista lo maneja). */
    silent?: boolean
    _retried?: boolean
    _slowTimer?: ReturnType<typeof setTimeout>
    _slow?: boolean
  }
}

const SLOW_MS = 3000
const RETRY_DELAY_MS = 3000

export const http = axios.create({
  baseURL: `${import.meta.env.VITE_API_URL ?? ''}/api`,
  timeout: 70000, // cold start de Render (~50 s)
})

http.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const auth = useAuthStore()
  if (auth.token) config.headers.set('Authorization', `Bearer ${auth.token}`)

  const ui = useUiStore()
  config._slowTimer = setTimeout(() => {
    config._slow = true
    ui.slowRequests++
  }, SLOW_MS)
  return config
})

function finish(config: InternalAxiosRequestConfig | undefined) {
  if (!config) return
  clearTimeout(config._slowTimer)
  if (config._slow) {
    config._slow = false
    const ui = useUiStore()
    ui.slowRequests = Math.max(0, ui.slowRequests - 1)
  }
}

http.interceptors.response.use(
  (res: AxiosResponse) => {
    finish(res.config)
    return res
  },
  async (err: AxiosError<ApiError>) => {
    const config = err.config
    finish(config)

    // Error de red (sin respuesta, no timeout): reintentar una sola vez tras 3 s.
    if (config && !err.response && err.code !== 'ECONNABORTED' && !config._retried) {
      config._retried = true
      await new Promise((r) => setTimeout(r, RETRY_DELAY_MS))
      return http.request(config)
    }

    const apiError = toApiError(err)
    const isLogin = config?.url?.includes('/auth/login')

    if (apiError.status === 401 && !isLogin) {
      const auth = useAuthStore()
      auth.logout()
      const { default: router } = await import('@/router')
      if (router.currentRoute.value.path !== '/login') router.push('/login')
      useUiStore().toast(apiError.message, 'error')
      return Promise.reject(apiError)
    }

    if (!config?.silent) useUiStore().toast(apiError.message, 'error')
    return Promise.reject(apiError)
  },
)

export function toApiError(err: unknown): ApiError {
  if (err && typeof err === 'object' && 'error' in err && 'message' in err) return err as ApiError
  const e = err as AxiosError<ApiError>
  if (e?.response) {
    const data = e.response.data
    if (data && typeof data === 'object' && 'error' in data) return { ...data, status: e.response.status }
    return { error: 'HTTP_ERROR', message: 'Ocurrió un error. Intenta de nuevo.', status: e.response.status }
  }
  if (e?.code === 'ECONNABORTED') {
    return { error: 'TIMEOUT', message: 'El servidor tardó demasiado. Intenta de nuevo.', status: 0 }
  }
  return { error: 'NETWORK_ERROR', message: 'Sin conexión. Revisa tu internet.', status: 0 }
}
