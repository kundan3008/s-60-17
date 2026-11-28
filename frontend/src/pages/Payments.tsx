import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api, type Payment, type PaymentStatus } from '../api'
import { useAuth } from '../auth'
import { formatDateTime, formatMoney } from '../format'
import { useLoad } from '../hooks'
import { Empty, Loading, Notice, PageHead, PaymentState } from '../components/ui'

const METHODS = [
  { value: 'UPI', label: 'UPI' },
  { value: 'CARD', label: 'Card' },
  { value: 'NET_BANKING', label: 'Net banking' },
]

interface Row {
  auctionId: number
  itemName: string
  amount: number | null
  payment: Payment | null
}

export function Payments() {
  const { session, is } = useAuth()
  const admin = is('ADMIN')
  const { data, error, loading, reload } = useLoad(async () => {
    const [payments, auctions] = await Promise.all([admin ? api.allPayments() : api.myPayments(), api.auctions()])
    return { payments, auctions }
  }, [admin], 10_000)
  const [notice, setNotice] = useState<{ tone: 'ok' | 'error'; text: string } | null>(null)

  if (loading && !data) return <Loading />

  const names = new Map((data?.auctions ?? []).map((a) => [a.auctionId, a.itemName]))
  const rows: Row[] = (data?.payments ?? []).map((p) => ({
    auctionId: p.auctionId,
    itemName: names.get(p.auctionId) ?? `Lot ${p.auctionId}`,
    amount: p.amount,
    payment: p,
  }))
  // Lots this user won whose payment record hasn't been created yet still need paying.
  if (!admin) {
    const known = new Set(rows.map((r) => r.auctionId))
    for (const a of data?.auctions ?? []) {
      if (a.status === 'CLOSED' && a.highestBidderId === session?.userId && !known.has(a.auctionId)) {
        rows.push({ auctionId: a.auctionId, itemName: a.itemName, amount: a.currentHighestBid, payment: null })
      }
    }
  }
  rows.sort((x, y) => Number(isDue(y)) - Number(isDue(x)) || y.auctionId - x.auctionId)

  const due = rows.filter(isDue)
  const totalDue = due.reduce((s, r) => s + Number(r.amount ?? 0), 0)

  async function pay(row: Row, method: string) {
    setNotice(null)
    try {
      const p = await api.pay(row.auctionId, method)
      setNotice({ tone: 'ok', text: `Paid ${formatMoney(p.amount)} for ${row.itemName}. Reference ${p.transactionRef}.` })
      reload()
    } catch (e) {
      setNotice({ tone: 'error', text: e instanceof Error ? e.message : 'Payment failed' })
    }
  }

  async function setStatus(p: Payment, status: PaymentStatus) {
    setNotice(null)
    try {
      await api.setPaymentStatus(p.paymentId, status)
      reload()
    } catch (e) {
      setNotice({ tone: 'error', text: e instanceof Error ? e.message : 'Update failed' })
    }
  }

  return (
    <>
      <PageHead
        title={admin ? 'All payments' : 'Payments'}
        sub={
          admin
            ? 'Every winner payment across the marketplace.'
            : due.length > 0
              ? `You have ${due.length} ${due.length === 1 ? 'lot' : 'lots'} to pay for, ${formatMoney(totalDue)} in total.`
              : 'Lots you win appear here when their auction closes.'
        }
      />
      {error && <Notice>{error}</Notice>}
      {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}

      {rows.length === 0 ? (
        <Empty title={admin ? 'No payments yet' : 'Nothing to pay for yet'}>
          {!admin && <Link to="/">Find something to bid on</Link>}
        </Empty>
      ) : (
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Lot</th>
                {admin && <th>Winner</th>}
                <th className="num">Amount</th>
                <th>Status</th>
                <th>Paid</th>
                <th aria-label="Actions" />
              </tr>
            </thead>
            <tbody>
              {rows.map((r) => (
                <tr key={r.auctionId}>
                  <td>
                    <Link to={`/auctions/${r.auctionId}`}>{r.itemName}</Link>
                    {r.payment?.transactionRef && <div className="muted small">{r.payment.transactionRef}</div>}
                  </td>
                  {admin && <td className="muted">User {r.payment?.winnerId}</td>}
                  <td className="num strong">{formatMoney(r.amount)}</td>
                  <td><PaymentState status={r.payment?.paymentStatus ?? 'PENDING'} /></td>
                  <td>
                    {r.payment?.paidAt ? formatDateTime(r.payment.paidAt) : '—'}
                    {r.payment?.paymentMethod && <div className="muted small">{methodLabel(r.payment.paymentMethod)}</div>}
                  </td>
                  <td className="actions">
                    {admin && r.payment ? (
                      <select
                        aria-label={`Change status for ${r.itemName}`}
                        value={r.payment.paymentStatus}
                        onChange={(e) => setStatus(r.payment!, e.target.value as PaymentStatus)}
                      >
                        {(['PENDING', 'COMPLETED', 'FAILED', 'REFUNDED'] as const).map((s) => (
                          <option key={s} value={s}>{s.charAt(0) + s.slice(1).toLowerCase()}</option>
                        ))}
                      </select>
                    ) : isDue(r) ? (
                      <PayControl onPay={(m) => pay(r, m)} amount={r.amount} />
                    ) : null}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}

function PayControl({ onPay, amount }: { onPay: (method: string) => Promise<void>; amount: number | null }) {
  const [method, setMethod] = useState('UPI')
  const [busy, setBusy] = useState(false)
  return (
    <div className="pay">
      <select aria-label="Payment method" value={method} onChange={(e) => setMethod(e.target.value)}>
        {METHODS.map((m) => (
          <option key={m.value} value={m.value}>{m.label}</option>
        ))}
      </select>
      <button
        className="btn btn-primary btn-sm"
        disabled={busy}
        onClick={async () => {
          setBusy(true)
          await onPay(method)
          setBusy(false)
        }}
      >
        {busy ? 'Paying…' : `Pay ${formatMoney(amount)}`}
      </button>
    </div>
  )
}

const isDue = (r: Row) => !r.payment || r.payment.paymentStatus === 'PENDING' || r.payment.paymentStatus === 'FAILED'
const methodLabel = (m: string) => METHODS.find((x) => x.value === m)?.label ?? m
