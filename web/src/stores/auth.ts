import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { Role, UserDto } from '@/api/types'
import { authApi } from '@/api/auth'
import { getItem, removeItem, setItem } from '@/lib/storage'

const TOKEN_KEY = 'tl_token'
const USER_KEY = 'tl_user'
const EXPIRES_KEY = 'tl_expires'
export const LAST_USERNAME_KEY = 'tl_last_username'
export const API_CACHE_NAME = 'api-me'

function loadUser(): UserDto | null {
  try {
    const raw = getItem(USER_KEY)
    return raw ? (JSON.parse(raw) as UserDto) : null
  } catch {
    return null
  }
}

function isExpired(expiresAt: string | null): boolean {
  if (!expiresAt) return true
  const t = Date.parse(expiresAt)
  return Number.isNaN(t) || t <= Date.now()
}

export function homeFor(role: Role | undefined): string {
  if (role === 'ADMIN') return '/admin/tablero'
  if (role === 'WORKER') return '/hoy'
  return '/login'
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(null)
  const user = ref<UserDto | null>(null)
  const expiresAt = ref<string | null>(null)

  // Restaurar la sesión; si el token venció, se borra.
  const storedExpires = getItem(EXPIRES_KEY)
  if (getItem(TOKEN_KEY) && !isExpired(storedExpires)) {
    token.value = getItem(TOKEN_KEY)
    user.value = loadUser()
    expiresAt.value = storedExpires
  } else {
    clearStorage()
  }

  const isLoggedIn = computed(() => !!token.value && !!user.value && !isExpired(expiresAt.value))
  const role = computed(() => user.value?.role)

  async function login(username: string, password: string) {
    const res = await authApi.login(username.trim().toLowerCase(), password)
    token.value = res.token
    user.value = res.user
    expiresAt.value = res.expiresAt
    setItem(TOKEN_KEY, res.token)
    setItem(USER_KEY, JSON.stringify(res.user))
    setItem(EXPIRES_KEY, res.expiresAt)
    setItem(LAST_USERNAME_KEY, res.user.username)
    return res.user
  }

  function logout() {
    token.value = null
    user.value = null
    expiresAt.value = null
    clearStorage()
    // Borrar los datos del trabajador guardados por el service worker.
    if ('caches' in window) caches.delete(API_CACHE_NAME).catch(() => {})
  }

  function forgetUsername() {
    removeItem(LAST_USERNAME_KEY)
  }

  return { token, user, expiresAt, isLoggedIn, role, login, logout, forgetUsername }
})

function clearStorage() {
  removeItem(TOKEN_KEY)
  removeItem(USER_KEY)
  removeItem(EXPIRES_KEY)
}
