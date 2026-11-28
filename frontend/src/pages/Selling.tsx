import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, type AuctionInput } from '../api'
import { formatDateTime, formatMoney, toInputValue, toLocalDateTime } from '../format'
import { useLoad } from '../hooks'
import { AuctionState, Empty, Loading, Notice, PageHead } from '../components/ui'

export function Selling() {
  const { data, error, loading } = useLoad(api.myAuctions, [], 10_000)
  const rows = [...(data ?? [])].sort((a, b) => b.auctionId - a.auctionId)

  return (
    <>
      <PageHead
        title="Selling"
        sub="Lots you’ve listed. Close a lot early to award it to the current highest bidder."
        actions={<Link to="/selling/new" className="btn btn-primary">List an item</Link>}
      />
      {error && <Notice>{error}</Notice>}
      {loading && !data ? (
        <Loading />
      ) : rows.length === 0 ? (
        <Empty title="You haven’t listed anything yet">
          <Link to="/selling/new">List your first item</Link>
        </Empty>
      ) : (
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Lot</th>
                <th>Item</th>
                <th className="num">Starting</th>
                <th className="num">Highest bid</th>
                <th>Closes</th>
                <th>Status</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((a) => (
                <tr key={a.auctionId}>
                  <td className="muted">{a.auctionId}</td>
                  <td><Link to={`/auctions/${a.auctionId}`}>{a.itemName}</Link></td>
                  <td className="num">{formatMoney(a.startingPrice)}</td>
                  <td className="num strong">{formatMoney(a.currentHighestBid)}</td>
                  <td>{formatDateTime(a.endTime)}</td>
                  <td><AuctionState auction={a} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}

const DURATIONS = [
  { label: '10 min', minutes: 10 },
  { label: '1 hour', minutes: 60 },
  { label: '1 day', minutes: 1440 },
  { label: '3 days', minutes: 4320 },
]

export function AuctionForm() {
  const params = useParams()
  const editId = params.id ? Number(params.id) : null
  const navigate = useNavigate()

  const [form, setForm] = useState(() => {
    const start = new Date()
    const end = new Date(start.getTime() + 60 * 60_000)
    return {
      itemName: '',
      description: '',
      startingPrice: '',
      minIncrement: '10',
      startTime: toInputValue(start),
      endTime: toInputValue(end),
    }
  })
  const [loaded, setLoaded] = useState(editId == null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (editId == null) return
    api
      .auction(editId)
      .then((a) => {
        setForm({
          itemName: a.itemName,
          description: a.description ?? '',
          startingPrice: String(a.startingPrice),
          minIncrement: String(a.minIncrement),
          startTime: a.startTime.slice(0, 16),
          endTime: a.endTime.slice(0, 16),
        })
        setLoaded(true)
      })
      .catch((e) => setError(e.message))
  }, [editId])

  const set = (k: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) =>
    setForm((f) => ({ ...f, [k]: e.target.value }))

  function setDuration(minutes: number) {
    const start = new Date(form.startTime)
    const base = isNaN(start.getTime()) ? new Date() : start
    setForm((f) => ({ ...f, endTime: toInputValue(new Date(base.getTime() + minutes * 60_000)) }))
  }

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (new Date(form.endTime) <= new Date(form.startTime)) {
      setError('The closing time must be after the opening time.')
      return
    }
    const input: AuctionInput = {
      itemName: form.itemName.trim(),
      description: form.description.trim(),
      startingPrice: Number(form.startingPrice),
      minIncrement: Number(form.minIncrement),
      startTime: toLocalDateTime(form.startTime),
      endTime: toLocalDateTime(form.endTime),
    }
    setBusy(true)
    setError(null)
    try {
      const a = editId == null ? await api.createAuction(input) : await api.updateAuction(editId, input)
      navigate(`/auctions/${a.auctionId}`)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not save the auction')
    } finally {
      setBusy(false)
    }
  }

  if (!loaded && !error) return <Loading />

  return (
    <div className="narrow">
      <PageHead
        title={editId == null ? 'List an item' : `Edit lot ${editId}`}
        sub={editId == null ? 'Set a starting price and a closing time. The lot goes live at its opening time.' : 'Changes apply immediately to bidders.'}
      />
      {error && <Notice>{error}</Notice>}
      <form onSubmit={submit} className="form form-card">
        <label className="field">
          <span>Item name</span>
          <input required minLength={2} maxLength={150} value={form.itemName} onChange={set('itemName')} placeholder="e.g. 1968 Omega Seamaster" />
        </label>
        <label className="field">
          <span>Description</span>
          <textarea rows={4} maxLength={500} value={form.description} onChange={set('description')} placeholder="Condition, provenance, what’s included" />
          <small>{form.description.length}/500</small>
        </label>
        <div className="row-2">
          <label className="field">
            <span>Starting price</span>
            <div className="money-input">
              <span aria-hidden>₹</span>
              <input type="number" step="0.01" min="1" required value={form.startingPrice} onChange={set('startingPrice')} />
            </div>
          </label>
          <label className="field">
            <span>Bid increment</span>
            <div className="money-input">
              <span aria-hidden>₹</span>
              <input type="number" step="0.01" min="0.5" required value={form.minIncrement} onChange={set('minIncrement')} />
            </div>
            <small>Each new bid must beat the last by this much</small>
          </label>
        </div>
        <div className="row-2">
          <label className="field">
            <span>Opens</span>
            <input type="datetime-local" required value={form.startTime} onChange={set('startTime')} />
          </label>
          <label className="field">
            <span>Closes</span>
            <input type="datetime-local" required value={form.endTime} onChange={set('endTime')} />
          </label>
        </div>
        <div className="quick" aria-label="Set duration">
          <span className="quick-label">Run for</span>
          {DURATIONS.map((d) => (
            <button type="button" key={d.minutes} className="chip" onClick={() => setDuration(d.minutes)}>
              {d.label}
            </button>
          ))}
        </div>
        {form.startingPrice && (
          <p className="hint">
            The first bid must be at least {formatMoney(Number(form.startingPrice))}; after that, {formatMoney(Number(form.minIncrement))} more than the current bid.
          </p>
        )}
        <div className="form-actions">
          <button type="button" className="btn btn-ghost" onClick={() => navigate(-1)}>Discard</button>
          <button className="btn btn-primary" disabled={busy}>
            {busy ? 'Saving…' : editId == null ? 'Publish listing' : 'Save changes'}
          </button>
        </div>
      </form>
    </div>
  )
}
