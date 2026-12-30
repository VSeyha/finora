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
 * Formats an ISO LocalDateTime string (e.g. "2026-12-30T09:30:00" or "2026-12-30T09:30")
 * into a clean readable timestamp ("2026-12-30 09:30").
 */
export function formatTransactionDateTime(value?: string | null): string {
  if (!value) return '—'
  const trimmed = value.trim()
  if (trimmed.length === 10 && !trimmed.includes('T')) {
    return `${trimmed} 00:00`
  }
  const normalized = trimmed.replace('T', ' ')
  // Strip seconds / timezone suffix if present -> YYYY-MM-DD HH:mm
  return normalized.length >= 16 ? normalized.slice(0, 16) : normalized
}
