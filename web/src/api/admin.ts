import { http } from './client'
import type {
  AssignmentDto,
  AssignmentPatch,
  AbsenceCreate,
  AbsenceDto,
  BoardDto,
  Dashboard,
  StatsRow,
  UserDto,
  WorkerCreate,
  WorkerUpdate,
  ZoneDto,
  ZoneRequest,
} from './types'

export const adminApi = {
  // Trabajadores
  workers: (includeInactive = false) =>
    http.get<UserDto[]>('/admin/workers', { params: { includeInactive } }).then((r) => r.data),
  createWorker: (body: WorkerCreate) =>
    http.post<UserDto>('/admin/workers', body, { silent: true }).then((r) => r.data),
  updateWorker: (id: number, body: WorkerUpdate) =>
    http.put<UserDto>(`/admin/workers/${id}`, body, { silent: true }).then((r) => r.data),
  resetPin: (id: number, pin: string) => http.post(`/admin/workers/${id}/reset-pin`, { pin }, { silent: true }),
  deactivateWorker: (id: number) => http.delete(`/admin/workers/${id}`),

  // Zonas
  zones: (includeInactive = false) =>
    http.get<ZoneDto[]>('/admin/zones', { params: { includeInactive } }).then((r) => r.data),
  createZone: (body: ZoneRequest) => http.post<ZoneDto>('/admin/zones', body, { silent: true }).then((r) => r.data),
  updateZone: (id: number, body: ZoneRequest, silent = true) =>
    http.put<ZoneDto>(`/admin/zones/${id}`, body, { silent }).then((r) => r.data),
  deleteZone: (id: number) => http.delete(`/admin/zones/${id}`),

  // Tablero
  board: (weekStart: string) => http.get<BoardDto>('/admin/board', { params: { weekStart } }).then((r) => r.data),
  createAssignment: (body: { date: string; zoneId: number; workerId?: number | null }) =>
    http.post<AssignmentDto>('/admin/assignments', body).then((r) => r.data),
  patchAssignment: (id: number, body: AssignmentPatch) =>
    http.patch<AssignmentDto>(`/admin/assignments/${id}`, body).then((r) => r.data),
  deleteAssignment: (id: number) => http.delete(`/admin/assignments/${id}`),

  // Semana (Fase 2)
  generate: (weekStart: string, overwrite: boolean) =>
    http.post<BoardDto>('/admin/board/generate', { weekStart, overwrite }).then((r) => r.data),
  duplicate: (fromWeekStart: string, toWeekStart: string) =>
    http.post<BoardDto>('/admin/board/duplicate', { fromWeekStart, toWeekStart }).then((r) => r.data),
  clearWeek: (weekStart: string) => http.delete('/admin/board', { params: { weekStart } }),
  whatsapp: (date: string) =>
    http.get<{ text: string }>('/admin/share/whatsapp', { params: { date } }).then((r) => r.data.text),
  dashboard: (from: string, to: string) =>
    http.get<Dashboard>('/admin/stats/dashboard', { params: { from, to } }).then((r) => r.data),
  stats: (weekStart: string) => http.get<StatsRow[]>('/admin/stats', { params: { weekStart } }).then((r) => r.data),

  // Ausencias (Fase 2)
  absences: (from: string, to: string) =>
    http.get<AbsenceDto[]>('/admin/absences', { params: { from, to } }).then((r) => r.data),
  createAbsence: (body: AbsenceCreate) =>
    http.post<AbsenceDto>('/admin/absences', body, { silent: true }).then((r) => r.data),
  deleteAbsence: (id: number) => http.delete(`/admin/absences/${id}`),
}
