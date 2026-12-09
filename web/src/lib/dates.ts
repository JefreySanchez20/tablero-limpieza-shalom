import dayjs from 'dayjs'
import utc from 'dayjs/plugin/utc'
import timezone from 'dayjs/plugin/timezone'
import isoWeek from 'dayjs/plugin/isoWeek'
import customParseFormat from 'dayjs/plugin/customParseFormat'
import 'dayjs/locale/es'

dayjs.extend(utc)
dayjs.extend(timezone)
dayjs.extend(isoWeek)
dayjs.extend(customParseFormat)
dayjs.locale('es')

export const TZ = 'America/Lima'
const FMT = 'YYYY-MM-DD'

const DAY_NAMES = ['Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado', 'Domingo']
const DAY_SHORT = ['Lun', 'Mar', 'Mié', 'Jue', 'Vie', 'Sáb', 'Dom']
export const DAY_LETTERS = ['L', 'M', 'M', 'J', 'V', 'S', 'D']

/** Parsea una fecha YYYY-MM-DD como fecha "pura" (sin corrimientos por zona horaria). */
function d(date: string) {
  return dayjs(date, FMT, true)
}

/** Hoy en Lima, como YYYY-MM-DD. Nunca usar toISOString() para esto. */
export function todayLima(): string {
  return dayjs().tz(TZ).format(FMT)
}

/** Lunes de la semana de `date`. */
export function weekStartOf(date: string = todayLima()): string {
  return d(date).isoWeekday(1).format(FMT)
}

export function addDays(date: string, days: number): string {
  return d(date).add(days, 'day').format(FMT)
}

/** 1 = lunes … 7 = domingo */
export function isoDay(date: string): number {
  return d(date).isoWeekday()
}

/** "Lunes 7 de diciembre" */
export function longDate(date: string): string {
  const x = d(date)
  return `${DAY_NAMES[x.isoWeekday() - 1]} ${x.date()} de ${x.format('MMMM')}`
}

/** "Lun 7" */
export function shortDay(date: string): string {
  const x = d(date)
  return `${DAY_SHORT[x.isoWeekday() - 1]} ${x.date()}`
}

export function dayName(date: string): string {
  return DAY_NAMES[d(date).isoWeekday() - 1]
}

/** "7 – 13 dic" o "29 dic – 4 ene" */
export function weekRange(weekStart: string): string {
  const a = d(weekStart)
  const b = a.add(6, 'day')
  const mon = (x: dayjs.Dayjs) => x.format('MMM').replace('.', '')
  return a.month() === b.month()
    ? `${a.date()} – ${b.date()} ${mon(b)}`
    : `${a.date()} ${mon(a)} – ${b.date()} ${mon(b)}`
}

/** Hora en Lima de un timestamp ISO: "8:15" */
export function timeLima(iso: string): string {
  return dayjs(iso).tz(TZ).format('H:mm')
}

// ---------- Meses (Resumen) ----------

/** Primer día del mes de `date`. */
export function monthStartOf(date: string = todayLima()): string {
  return d(date).startOf('month').format(FMT)
}

/** Último día del mes de `date`. */
export function monthEndOf(date: string): string {
  return d(date).endOf('month').format(FMT)
}

export function addMonths(date: string, months: number): string {
  return d(date).add(months, 'month').format(FMT)
}

/** "Diciembre 2026" */
export function monthLabel(date: string): string {
  const s = d(date).format('MMMM YYYY')
  return s.charAt(0).toUpperCase() + s.slice(1)
}

/** "16 nov" */
export function dayMonth(date: string): string {
  return d(date).format('D MMM').replace('.', '')
}
