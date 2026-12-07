import { http } from './client'
import type { LoginResponse, UserDto } from './types'

export const authApi = {
  login: (username: string, password: string) =>
    http.post<LoginResponse>('/auth/login', { username, password }, { silent: true }).then((r) => r.data),
  me: () => http.get<UserDto>('/auth/me').then((r) => r.data),
  pushPublicKey: () => http.get<{ publicKey: string }>('/push/public-key', { silent: true }).then((r) => r.data.publicKey),
  changePassword: (currentPassword: string, newPassword: string) =>
    http.patch('/auth/password', { currentPassword, newPassword }, { silent: true }),
}
