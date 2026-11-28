const money = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 })

export const formatMoney = (n: number | null | undefined) => (n == null ? '—' : money.format(Number(n)))

// The backend uses java.time.LocalDateTime (no zone), so timestamps are read and
// written as the server's local wall-clock time.
export const parseTime = (s: string) => new Date(s)

export function formatDateTime(s: string | null | undefined) {
  if (!s) return '—'
  return parseTime(s).toLocaleString(undefined, {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  })
}

export function timeAgo(s: string) {
  const diff = (Date.now() - parseTime(s).getTime()) / 1000
  if (diff < 45) return 'just now'
  if (diff < 3600) return `${Math.round(diff / 60)} min ago`
  if (diff < 86400) return `${Math.round(diff / 3600)} h ago`
  return formatDateTime(s)
}

export function remaining(ms: number) {
  if (ms <= 0) return 'Ended'
  const s = Math.floor(ms / 1000)
  const d = Math.floor(s / 86400)
  const h = Math.floor((s % 86400) / 3600)
  const m = Math.floor((s % 3600) / 60)
  const sec = s % 60
  if (d > 0) return `${d}d ${h}h`
  if (h > 0) return `${h}h ${String(m).padStart(2, '0')}m`
  return `${m}:${String(sec).padStart(2, '0')}`
}

/** "2026-11-29T14:30" from a datetime-local input → "2026-11-29T14:30:00" for LocalDateTime. */
export const toLocalDateTime = (v: string) => (v.length === 16 ? `${v}:00` : v)

/** Date → value for a datetime-local input. */
export function toInputValue(d: Date) {
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

export function minNextBid(a: { currentHighestBid: number | null; startingPrice: number; minIncrement: number }) {
  return a.currentHighestBid != null
    ? Number(a.currentHighestBid) + Number(a.minIncrement)
    : Number(a.startingPrice)
}
