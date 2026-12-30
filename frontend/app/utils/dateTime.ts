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
