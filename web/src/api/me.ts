import { http } from './client'
import type { AssignmentDto, BoardDto, WorkerAssignmentPatch } from './types'

export const meApi = {
  /** `fromCache` = el service worker respondió con datos guardados (sin conexión). */
  today: () =>
    http.get<AssignmentDto[]>('/me/today').then((r) => ({
      items: r.data,
      fromCache: r.headers['x-from-cache'] === '1',
    })),
  week: (weekStart?: string) =>
    http.get<BoardDto>('/me/week', { params: weekStart ? { weekStart } : {} }).then((r) => ({
      board: r.data,
      fromCache: r.headers['x-from-cache'] === '1',
    })),
  /** Sube la foto (ya comprimida). `onProgress` recibe 0–100. */
  uploadPhoto: (id: number, file: Blob, filename: string, onProgress?: (pct: number) => void) => {
    const form = new FormData()
    form.append('file', file, filename)
    return http
      .post<AssignmentDto>(`/me/assignments/${id}/photo`, form, {
        silent: true,
        timeout: 120000,
        onUploadProgress: (e) => {
          if (onProgress && e.total) onProgress(Math.round((e.loaded / e.total) * 100))
        },
      })
      .then((r) => r.data)
  },
  subscribePush: (sub: { endpoint: string; keys: { p256dh: string; auth: string } }) =>
    http.post('/me/push-subscription', sub, { silent: true }),
  unsubscribePush: (endpoint: string) =>
    http.delete('/me/push-subscription', { data: { endpoint }, silent: true }),
  patch: (id: number, body: WorkerAssignmentPatch) =>
    http.patch<AssignmentDto>(`/me/assignments/${id}`, body).then((r) => r.data),
}
