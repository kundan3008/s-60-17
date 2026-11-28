import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, type Auction } from '../api'
import { useAuth } from '../auth'
import { formatMoney, parseTime } from '../format'
import { useLoad, useNow } from '../hooks'
import { AuctionState, Empty, Loading, Notice, PageHead, effectiveStatus } from '../components/ui'

type Filter = 'live' | 'upcoming' | 'ended' | 'all'

const FILTERS: { id: Filter; label: string }[] = [
  { id: 'live', label: 'Live' },
  { id: 'upcoming', label: 'Opening soon' },
  { id: 'ended', label: 'Ended' },
  { id: 'all', label: 'All' },
]

export function Auctions() {
  const { is } = useAuth()
  const { data, error, loading } = useLoad(api.auctions, [], 10_000)
  const [filter, setFilter] = useState<Filter>('live')
  const [query, setQuery] = useState('')
  const now = useNow(5000)

  const counts = useMemo(() => {
    const c = { live: 0, upcoming: 0, ended: 0, all: 0 }
    for (const a of data ?? []) {
      c.all++
      c[bucket(a, now)]++
    }
    return c
  }, [data, now])

  const rows = useMemo(() => {
    const q = query.trim().toLowerCase()
    return (data ?? [])
      .filter((a) => filter === 'all' || bucket(a, now) === filter)
      .filter((a) => !q || a.itemName.toLowerCase().includes(q) || (a.description ?? '').toLowerCase().includes(q))
      .sort((a, b) => sortKey(a, now) - sortKey(b, now))
  }, [data, filter, query, now])

  return (
    <>
      <PageHead
        title="Auctions"
        sub="Every lot closes at its end time. The highest bid at that moment wins."
        actions={
          is('SELLER', 'ADMIN') && (
            <Link to="/selling/new" className="btn btn-secondary">List an item</Link>
          )
        }
      />

      <div className="toolbar">
        <div className="tabs" role="tablist" aria-label="Filter auctions">
          {FILTERS.map((f) => (
            <button
              key={f.id}
              role="tab"
              aria-selected={filter === f.id}
              className={`tab ${filter === f.id ? 'tab-on' : ''}`}
              onClick={() => setFilter(f.id)}
            >
              {f.label}
              <span className="tab-count">{counts[f.id]}</span>
            </button>
          ))}
        </div>
        <input
          className="search"
          type="search"
          placeholder="Search lots"
          aria-label="Search lots"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
        />
      </div>

      {error && <Notice>{error}</Notice>}
      {loading && !data ? (
        <Loading />
      ) : rows.length === 0 ? (
        <Empty title={query ? `No lots match “${query}”` : emptyTitle(filter)}>
          {is('SELLER', 'ADMIN') && filter !== 'ended' && <Link to="/selling/new">List the first item</Link>}
        </Empty>
      ) : (
        <ol className="catalogue">
          {rows.map((a) => (
            <LotRow key={a.auctionId} auction={a} />
          ))}
        </ol>
      )}
    </>
  )
}

function LotRow({ auction: a }: { auction: Auction }) {
  const hasBids = a.currentHighestBid != null
  return (
    <li>
      <Link to={`/auctions/${a.auctionId}`} className="lot">
        <span className="lot-no">Lot {a.auctionId}</span>
        <span className="lot-main">
          <span className="lot-name">{a.itemName}</span>
          {a.description && <span className="lot-desc">{a.description}</span>}
        </span>
        <span className="lot-price">
          <span className="lot-amount">{formatMoney(hasBids ? a.currentHighestBid : a.startingPrice)}</span>
          <span className="lot-price-label">{hasBids ? 'Current bid' : 'Starting price'}</span>
        </span>
        <span className="lot-state">
          <AuctionState auction={a} />
        </span>
      </Link>
    </li>
  )
}

function bucket(a: Auction, now: number): Exclude<Filter, 'all'> {
  const s = effectiveStatus(a, now)
  return s === 'ACTIVE' ? 'live' : s === 'UPCOMING' ? 'upcoming' : 'ended'
}

/** Live lots ending soonest first, then upcoming by opening time, then most recently ended. */
function sortKey(a: Auction, now: number) {
  const s = effectiveStatus(a, now)
  if (s === 'ACTIVE') return parseTime(a.endTime).getTime()
  if (s === 'UPCOMING') return 1e15 + parseTime(a.startTime).getTime()
  return 3e15 - parseTime(a.endTime).getTime()
}

function emptyTitle(f: Filter) {
  if (f === 'live') return 'No auctions are live right now'
  if (f === 'upcoming') return 'Nothing is scheduled to open'
  if (f === 'ended') return 'No auctions have ended yet'
  return 'No auctions yet'
}
