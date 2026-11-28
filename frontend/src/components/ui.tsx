import type { ReactNode } from 'react'
import type { Auction, AuctionStatus, PaymentStatus } from '../api'
import { useNow } from '../hooks'
import { parseTime, remaining } from '../format'

const ENDING_SOON_MS = 15 * 60 * 1000

export function AuctionState({ auction }: { auction: Auction }) {
  const now = useNow(1000)
  const end = parseTime(auction.endTime).getTime()
  const start = parseTime(auction.startTime).getTime()
  const status = effectiveStatus(auction, now)

  if (status === 'ACTIVE') {
    const left = end - now
    const soon = left < ENDING_SOON_MS
    return (
      <span className={`state ${soon ? 'state-soon' : 'state-live'}`}>
        <span className="dot" aria-hidden />
        {soon ? `Ends in ${remaining(left)}` : `Live, ${remaining(left)} left`}
      </span>
    )
  }
  if (status === 'UPCOMING') return <span className="state state-upcoming">Opens in {remaining(start - now)}</span>
  if (status === 'CANCELLED') return <span className="state state-muted">Cancelled</span>
  return <span className="state state-muted">Closed</span>
}

/** The scheduler moves auctions between states every few seconds; reflect time-based changes immediately. */
export function effectiveStatus(a: Auction, now = Date.now()): AuctionStatus {
  if (a.status === 'CLOSED' || a.status === 'CANCELLED') return a.status
  const start = parseTime(a.startTime).getTime()
  const end = parseTime(a.endTime).getTime()
  if (now >= end) return 'CLOSED'
  if (now < start) return 'UPCOMING'
  return 'ACTIVE'
}

const PAYMENT_LABEL: Record<PaymentStatus, string> = {
  PENDING: 'Awaiting payment',
  COMPLETED: 'Paid',
  FAILED: 'Failed',
  REFUNDED: 'Refunded',
}

export function PaymentState({ status }: { status: PaymentStatus }) {
  const cls = status === 'COMPLETED' ? 'state-live' : status === 'PENDING' ? 'state-soon' : 'state-muted'
  return <span className={`state ${cls}`}>{PAYMENT_LABEL[status] ?? status}</span>
}

export function Notice({ tone = 'error', children }: { tone?: 'error' | 'ok' | 'info'; children: ReactNode }) {
  return (
    <div className={`notice notice-${tone}`} role={tone === 'error' ? 'alert' : 'status'}>
      {children}
    </div>
  )
}

export function Empty({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="empty">
      <p className="empty-title">{title}</p>
      {children && <div className="empty-body">{children}</div>}
    </div>
  )
}

export function PageHead({ title, sub, actions }: { title: string; sub?: ReactNode; actions?: ReactNode }) {
  return (
    <header className="page-head">
      <div>
        <h1>{title}</h1>
        {sub && <p className="page-sub">{sub}</p>}
      </div>
      {actions && <div className="page-actions">{actions}</div>}
    </header>
  )
}

export function Loading() {
  return <div className="loading" aria-busy="true">Loading…</div>
}
