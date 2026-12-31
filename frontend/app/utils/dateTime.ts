/**
 * Returns the current local date & time formatted for HTML <input type="datetime-local">
 * (YYYY-MM-DDTHH:mm).
 */
export function nowLocalDateTimeInput(): string {
  const d = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

/**
 * Returns the current local calendar date as YYYY-MM-DD (never shifted to UTC).
 */
export function todayLocalDate(): string {
  const d = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

/**
 * Formats an ISO date range for the selected dashboard expense period (DAY / WEEK / MONTH / YEAR).
 */
export function formatExpensePeriodRange(
  period: 'DAY' | 'WEEK' | 'MONTH' | 'YEAR',
  fromDate?: string | null,
  toDate?: string | null,
  locale: string = 'en',
): string {
  const parseDate = (iso?: string | null): Date | null => {
    if (!iso) return null
    const m = iso.trim().match(/^(\d{4})-(\d{2})-(\d{2})/)
    if (!m) return null
    return new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3]))
  }

  const start = parseDate(fromDate) || new Date()
  const end = parseDate(toDate) || start
  const bcp47 = locale === 'km' ? 'km-KH' : 'en-US'

  if (period === 'DAY') {
    return new Intl.DateTimeFormat(bcp47, { dateStyle: 'medium' }).format(start)
  }
  if (period === 'WEEK') {
    const sameYear = start.getFullYear() === end.getFullYear()
    const startFmt = new Intl.DateTimeFormat(bcp47, { month: 'short', day: 'numeric' }).format(start)
    const endFmt = new Intl.DateTimeFormat(bcp47, {
      month: 'short',
      day: 'numeric',
      ...(sameYear ? {} : { year: 'numeric' }),
    }).format(end)
    return sameYear ? `${startFmt} – ${endFmt}, ${end.getFullYear()}` : `${startFmt} – ${endFmt}`
  }
  if (period === 'MONTH') {
    return new Intl.DateTimeFormat(bcp47, { month: 'short', year: 'numeric' }).format(start)
  }
  return String(start.getFullYear())
}

/**
 * Formats an ISO LocalDateTime string (e.g. "2026-12-30T09:30:00" or "2026-12-30")
 * into a localized date & time string matching the active app locale:
 * - English ("en"): "Dec 30, 2026, 9:30 AM"
 * - Khmer ("km"):   "30 ធ្នូ 2026, 9:30 AM"
 */
export function formatTransactionDateTime(value?: string | null, locale: string = 'en'): string {
  if (!value) return '—'
  const trimmed = value.trim()

  // Parse wall-clock components directly so LocalDateTime never shifts across timezones
  const match = trimmed.match(/^(\d{4})-(\d{2})-(\d{2})(?:[T ](\d{2}):(\d{2})(?::(\d{2}))?)?/)
  if (!match) {
    const parsed = new Date(trimmed)
    if (Number.isNaN(parsed.getTime())) return trimmed
    return new Intl.DateTimeFormat(locale === 'km' ? 'km-KH' : 'en-US', {
      dateStyle: 'medium',
      timeStyle: 'short',
    }).format(parsed)
  }

  const year = Number(match[1])
  const month = Number(match[2])
  const day = Number(match[3])
  const hour = match[4] !== undefined ? Number(match[4]) : 0
  const minute = match[5] !== undefined ? Number(match[5]) : 0
  const second = match[6] !== undefined ? Number(match[6]) : 0

  const localDate = new Date(year, month - 1, day, hour, minute, second)
  const bcp47 = locale === 'km' ? 'km-KH' : 'en-US'
  return new Intl.DateTimeFormat(bcp47, {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(localDate)
}
