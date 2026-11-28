import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, type Auction, type Bid } from '../api'
import { useAuth } from '../auth'
import { formatDateTime, formatMoney, minNextBid, parseTime, remaining, timeAgo } from '../format'
import { useLoad, useNow } from '../hooks'
import { Empty, Loading, Notice, effectiveStatus } from '../components/ui'

export function AuctionDetail() {
  const id = Number(useParams().id)
  const { session } = useAuth()
  const auction = useLoad(() => api.auction(id), [id], 4000)
  const bids = useLoad<Bid[]>(() => (session ? api.bidsFor(id) : Promise.resolve([])), [id, session?.token], 4000)

  if (auction.loading && !auction.data) return <Loading />
  if (!auction.data) return <Notice>{auction.error ?? 'Auction not found.'}</Notice>

  const a = auction.data
  const refresh = () => {
    auction.reload()
    bids.reload()
  }

  return (
    <>
      <Link to="/" className="back">All auctions</Link>
      <div className="detail">
        <section className="detail-main">
          <p className="lot-no">Lot {a.auctionId}</p>
          <h1 className="detail-title">{a.itemName}</h1>
          {a.description && <p className="detail-desc">{a.description}</p>}

          <dl className="facts">
            <div><dt>Starting price</dt><dd>{formatMoney(a.startingPrice)}</dd></div>
            <div><dt>Bid increment</dt><dd>{formatMoney(a.minIncrement)}</dd></div>
            <div><dt>Opens</dt><dd>{formatDateTime(a.startTime)}</dd></div>
            <div><dt>Closes</dt><dd>{formatDateTime(a.endTime)}</dd></div>
          </dl>

          <h2 className="section-title">Bid history</h2>
          {!session ? (
            <Empty title="Sign in to see who’s bidding">
              <Link to="/login" state={{ from: `/auctions/${id}` }}>Sign in</Link>
            </Empty>
          ) : bids.error ? (
            <Notice>{bids.error}</Notice>
          ) : (
            <BidLadder bids={bids.data ?? []} myId={session.userId} />
          )}
        </section>

        <aside className="detail-side">
          <BidPanel auction={a} bids={bids.data ?? []} onChange={refresh} />
        </aside>
      </div>
    </>
  )
}

function BidLadder({ bids, myId }: { bids: Bid[]; myId: number }) {
  const sorted = [...bids].sort((x, y) => Number(y.bidAmount) - Number(x.bidAmount))
  if (sorted.length === 0) return <Empty title="No bids yet">The first bid at the starting price takes the lead.</Empty>
  const leaderId = sorted.find((b) => b.status !== 'WITHDRAWN')?.bidId
  return (
    <ol className="ladder">
      {sorted.map((b) => (
        <li key={b.bidId} className={`rung ${b.bidId === leaderId ? 'rung-lead' : ''} ${b.status === 'WITHDRAWN' ? 'rung-out' : ''}`}>
          <span className="rung-amount">{formatMoney(b.bidAmount)}</span>
          <span className="rung-who">
            {b.userId === myId ? 'You' : b.bidderName}
            {b.status === 'WITHDRAWN' && <span className="rung-tag">withdrawn</span>}
          </span>
          <span className="rung-time" title={formatDateTime(b.bidTime)}>{timeAgo(b.bidTime)}</span>
        </li>
      ))}
    </ol>
  )
}

function BidPanel({ auction: a, bids, onChange }: { auction: Auction; bids: Bid[]; onChange: () => void }) {
  const { session, is } = useAuth()
  const navigate = useNavigate()
  const now = useNow(1000)
  const status = effectiveStatus(a, now)
  const next = minNextBid(a)
  const [amount, setAmount] = useState(String(next))
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [placed, setPlaced] = useState<Bid | null>(null)

  // Keep the suggested amount in step with the market unless the user typed something higher.
  useEffect(() => {
    setAmount((v) => (Number(v) >= next ? v : String(next)))
  }, [next])

  const isOwner = session && (session.userId === a.sellerId || session.role === 'ADMIN')
  const leading = session && a.highestBidderId === session.userId
  const hasBids = a.currentHighestBid != null
  const end = parseTime(a.endTime).getTime()
  const start = parseTime(a.startTime).getTime()

  async function bid(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setPlaced(null)
    try {
      const b = await api.placeBid(a.auctionId, Number(amount))
      setPlaced(b)
      onChange()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Bid failed')
    } finally {
      setBusy(false)
    }
  }

  async function ownerAction(kind: 'close' | 'cancel') {
    const msg =
      kind === 'close'
        ? 'Close this auction now? The current highest bidder wins and a payment request is created.'
        : 'Cancel this auction? Bidders will no longer be able to bid.'
    if (!confirm(msg)) return
    setBusy(true)
    setError(null)
    try {
      if (kind === 'close') await api.closeAuction(a.auctionId)
      else await api.cancelAuction(a.auctionId)
      onChange()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Action failed')
    } finally {
      setBusy(false)
    }
  }

  const ended = status === 'CLOSED' || status === 'CANCELLED'

  return (
    <div className={`panel ${status === 'ACTIVE' && end - now < 15 * 60_000 ? 'panel-soon' : ''}`}>
      <div className="panel-head">
        <span className="panel-label">{ended ? (hasBids ? 'Winning bid' : 'Result') : hasBids ? 'Current bid' : 'Starting price'}</span>
        <span className="panel-clock" aria-live="off">
          {status === 'ACTIVE' && remaining(end - now)}
          {status === 'UPCOMING' && `Opens in ${remaining(start - now)}`}
          {status === 'CLOSED' && 'Closed'}
          {status === 'CANCELLED' && 'Cancelled'}
        </span>
      </div>

      <p className="panel-price">
        {ended && !hasBids ? <span className="panel-none">No bids</span> : formatMoney(hasBids ? a.currentHighestBid : a.startingPrice)}
      </p>
      <p className="panel-meta">
        {bids.filter((b) => b.status !== 'WITHDRAWN').length} bids
        {leading && !ended && <strong className="lead-tag">You’re the highest bidder</strong>}
      </p>

      {error && <Notice>{error}</Notice>}
      {placed && (
        <Notice tone="ok">
          Bid of {formatMoney(placed.bidAmount)} placed. Handled by bidding-service on port {placed.handledByPort}.
        </Notice>
      )}

      {status === 'ACTIVE' && is('BIDDER', 'ADMIN') && session?.userId !== a.sellerId && (
        <form onSubmit={bid} className="bid-form">
          <label className="field">
            <span>Your bid</span>
            <div className="money-input">
              <span aria-hidden>₹</span>
              <input
                type="number"
                inputMode="decimal"
                step="0.01"
                min={next}
                required
                value={amount}
                onChange={(e) => setAmount(e.target.value)}
              />
            </div>
            <small>Enter {formatMoney(next)} or more</small>
          </label>
          <div className="quick">
            {[1, 2, 5].map((k) => {
              const v = hasBids ? Number(a.currentHighestBid) + Number(a.minIncrement) * k : Number(a.startingPrice) + Number(a.minIncrement) * (k - 1)
              return (
                <button type="button" key={k} className="chip" onClick={() => setAmount(String(v))}>
                  {formatMoney(v)}
                </button>
              )
            })}
          </div>
          <button className="btn btn-primary btn-block btn-lg" disabled={busy}>
            {busy ? 'Placing bid…' : `Place bid of ${formatMoney(Number(amount) || 0)}`}
          </button>
        </form>
      )}

      {status === 'ACTIVE' && !session && (
        <button className="btn btn-primary btn-block btn-lg" onClick={() => navigate('/login', { state: { from: `/auctions/${a.auctionId}` } })}>
          Sign in to bid
        </button>
      )}

      {status === 'ACTIVE' && session && is('SELLER') && session.userId !== a.sellerId && (
        <p className="panel-note">Seller accounts can’t bid. Create a bidder account to take part.</p>
      )}

      {status === 'UPCOMING' && <p className="panel-note">Bidding opens {formatDateTime(a.startTime)}.</p>}

      {status === 'CLOSED' && session && a.highestBidderId === session.userId && (
        <div className="won">
          <p><strong>You won this lot.</strong> Pay {formatMoney(a.currentHighestBid)} to complete the sale.</p>
          <Link to="/payments" className="btn btn-primary btn-block">Go to payment</Link>
        </div>
      )}

      {isOwner && !ended && (
        <div className="owner">
          <p className="owner-title">{session?.userId === a.sellerId ? 'Your listing' : 'Admin controls'}</p>
          <div className="owner-actions">
            {status === 'ACTIVE' && (
              <button className="btn btn-secondary btn-sm" disabled={busy} onClick={() => ownerAction('close')}>
                Close now
              </button>
            )}
            <Link to={`/selling/${a.auctionId}/edit`} className="btn btn-ghost btn-sm">Edit</Link>
            <button className="btn btn-danger-ghost btn-sm" disabled={busy} onClick={() => ownerAction('cancel')}>
              Cancel auction
            </button>
          </div>
        </div>
      )}
    </div>
  )
}
