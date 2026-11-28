import { Link } from 'react-router-dom'
import { api, type Auction, type Bid } from '../api'
import { useAuth } from '../auth'
import { formatDateTime, formatMoney } from '../format'
import { useLoad } from '../hooks'
import { Empty, Loading, Notice, PageHead, effectiveStatus } from '../components/ui'

interface Row {
  auction: Auction | undefined
  auctionId: number
  myTop: Bid
  count: number
}

export function MyBids() {
  const { session } = useAuth()
  const { data, error, loading, reload } = useLoad(async () => {
    const [bids, auctions] = await Promise.all([api.myBids(), api.auctions()])
    return { bids, auctions }
  }, [], 8000)

  if (loading && !data) return <Loading />

  const byAuction = new Map<number, Row>()
  for (const b of data?.bids ?? []) {
    const r = byAuction.get(b.auctionId)
    if (!r) {
      byAuction.set(b.auctionId, {
        auction: data!.auctions.find((a) => a.auctionId === b.auctionId),
        auctionId: b.auctionId,
        myTop: b,
        count: 1,
      })
    } else {
      r.count++
      if (Number(b.bidAmount) > Number(r.myTop.bidAmount)) r.myTop = b
    }
  }
  const rows = [...byAuction.values()].sort((a, b) => b.myTop.bidId - a.myTop.bidId)

  async function withdraw(bid: Bid) {
    if (!confirm(`Withdraw your bid of ${formatMoney(bid.bidAmount)}?`)) return
    try {
      await api.withdrawBid(bid.bidId)
      reload()
    } catch (e) {
      alert(e instanceof Error ? e.message : 'Could not withdraw the bid')
    }
  }

  return (
    <>
      <PageHead title="My bids" sub="One row per lot, showing your highest bid." />
      {error && <Notice>{error}</Notice>}
      {rows.length === 0 ? (
        <Empty title="You haven’t bid on anything yet">
          <Link to="/">Browse live auctions</Link>
        </Empty>
      ) : (
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Lot</th>
                <th className="num">Your bid</th>
                <th className="num">Current bid</th>
                <th>Standing</th>
                <th>Closes</th>
                <th aria-label="Actions" />
              </tr>
            </thead>
            <tbody>
              {rows.map((r) => {
                const a = r.auction
                const status = a ? effectiveStatus(a) : 'CLOSED'
                const leading = a?.highestBidderId === session?.userId
                const standing =
                  status === 'CANCELLED' ? 'Cancelled'
                  : status === 'CLOSED' ? (leading ? 'Won' : 'Outbid')
                  : leading ? 'Leading' : 'Outbid'
                const tone = standing === 'Won' || standing === 'Leading' ? 'state-live' : standing === 'Outbid' ? 'state-soon' : 'state-muted'
                return (
                  <tr key={r.auctionId}>
                    <td>
                      <Link to={`/auctions/${r.auctionId}`}>{a?.itemName ?? `Lot ${r.auctionId}`}</Link>
                      <div className="muted small">{r.count} {r.count === 1 ? 'bid' : 'bids'}</div>
                    </td>
                    <td className="num">{formatMoney(r.myTop.bidAmount)}</td>
                    <td className="num strong">{formatMoney(a?.currentHighestBid)}</td>
                    <td><span className={`state ${tone}`}>{standing}</span></td>
                    <td>{a ? formatDateTime(a.endTime) : '—'}</td>
                    <td className="actions">
                      {standing === 'Won' && <Link to="/payments" className="btn btn-ghost btn-sm">Payment</Link>}
                      {status === 'ACTIVE' && r.myTop.status !== 'WITHDRAWN' && (
                        <button className="btn btn-ghost btn-sm" onClick={() => withdraw(r.myTop)}>Withdraw</button>
                      )}
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}
