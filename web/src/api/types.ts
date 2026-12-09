// Tipos que reflejan los DTOs de ../CLAUDE.md (fuente de verdad del contrato).

export type Role = 'ADMIN' | 'WORKER'
export type AssignmentStatus = 'PENDING' | 'DONE' | 'SKIPPED'

export interface UserDto {
  id: number
  username: string
  fullName: string
  role: Role
  phone: string | null
  color: string
  active: boolean
}

export interface ChecklistItemDto {
  id: number
  text: string
  position: number
}

export interface ZoneDto {
  id: number
  name: string
  description: string | null
  difficulty: 1 | 2 | 3
  daysOfWeek: number[]
  active: boolean
  sortOrder: number
  checklist: ChecklistItemDto[]
}

export interface AssignmentDto {
  id: number
  date: string
  position: number
  status: AssignmentStatus
  doneAt: string | null
  note: string | null
  photoUrl: string | null
  /** La foto se borró sola por antigüedad (más de 90 días). */
  photoExpired: boolean
  zone: { id: number; name: string; difficulty: number }
  worker: { id: number; fullName: string; color: string } | null
  checklist: { id: number; text: string; done: boolean }[]
}

export interface AbsenceDto {
  id: number
  workerId: number
  workerName: string
  date: string
  reason: string | null
}

export interface BoardDto {
  weekStart: string
  days: { date: string; assignments: AssignmentDto[] }[]
  absences: AbsenceDto[]
}

export interface LoginResponse {
  token: string
  expiresAt: string
  user: UserDto
}

export interface ApiError {
  error: string
  message: string
  fields?: Record<string, string>
  lockedUntil?: string
  /** Solo del lado del cliente: código HTTP (0 = sin conexión). */
  status?: number
}

// ---- Requests ----

export interface WorkerCreate {
  username: string
  fullName: string
  phone?: string | null
  color?: string
  pin: string
}

export interface WorkerUpdate {
  fullName: string
  phone?: string | null
  color?: string
  active: boolean
}

export interface ZoneRequest {
  name: string
  description?: string | null
  difficulty: number
  daysOfWeek: number[]
  active?: boolean
  sortOrder?: number
  checklist: { id?: number; text: string }[]
}

export interface AssignmentPatch {
  date?: string
  workerId?: number
  clearWorker?: boolean
  position?: number
  status?: AssignmentStatus
  note?: string
}

export interface WorkerAssignmentPatch {
  status?: 'DONE' | 'PENDING'
  checklistDone?: number[]
  note?: string
}

// ---- Fase 2 ----

export interface StatsRow {
  workerId: number
  fullName: string
  assigned: number
  done: number
  skipped: number
  pending: number
  /** null si todavía no hay nada que medir */
  pct: number | null
}

export interface AbsenceCreate {
  workerId: number
  date: string
  reason?: string | null
  reassign: boolean
}

// ---------- Resumen (dashboard) ----------

export interface WeekPoint {
  weekStart: string
  /** null: esa semana no hubo nada que medir */
  pct: number | null
}

export interface DashboardTotals {
  assigned: number
  done: number
  skipped: number
  pending: number
  pct: number | null
  photoPct: number | null
  /** "HH:mm" en Lima */
  avgDoneTime: string | null
  absenceDays: number
}

export interface WorkerStats extends DashboardTotals {
  workerId: number
  fullName: string
  color: string
  trend: WeekPoint[]
}

export interface ZoneMiss {
  zoneId: number
  name: string
  assigned: number
  missed: number
  missPct: number
}

export interface Dashboard {
  from: string
  to: string
  totals: DashboardTotals
  teamTrend: WeekPoint[]
  workers: WorkerStats[]
  zones: ZoneMiss[]
}
