import { useState, type FormEvent } from 'react'
import { api } from '../api'
import { useAuth } from '../auth'
import { formatDateTime } from '../format'
import { useLoad } from '../hooks'
import { Empty, Loading, Notice, PageHead } from '../components/ui'

export function Account() {
  const { session, rename } = useAuth()
  const me = useLoad(api.me, [])
  const [name, setName] = useState(session?.name ?? '')
  const [msg, setMsg] = useState<{ tone: 'ok' | 'error'; text: string } | null>(null)

  async function save(e: FormEvent) {
    e.preventDefault()
    try {
      const u = await api.updateUser(session!.userId, name.trim())
      rename(u.name)
      setMsg({ tone: 'ok', text: 'Name updated.' })
    } catch (err) {
      setMsg({ tone: 'error', text: err instanceof Error ? err.message : 'Update failed' })
    }
  }

  if (me.loading && !me.data) return <Loading />

  return (
    <div className="narrow">
      <PageHead title="Your account" sub={session?.email} />
      {me.error && <Notice>{me.error}</Notice>}
      {msg && <Notice tone={msg.tone}>{msg.text}</Notice>}
      <form onSubmit={save} className="form form-card">
        <label className="field">
          <span>Display name</span>
          <input required minLength={2} maxLength={100} value={name} onChange={(e) => setName(e.target.value)} />
          <small>Shown to other bidders in bid history</small>
        </label>
        <dl className="facts facts-tight">
          <div><dt>Role</dt><dd>{me.data?.role}</dd></div>
          <div><dt>User ID</dt><dd>{me.data?.userId}</dd></div>
          <div><dt>Member since</dt><dd>{formatDateTime(me.data?.createdAt)}</dd></div>
        </dl>
        <div className="form-actions">
          <button className="btn btn-primary">Save changes</button>
        </div>
      </form>
    </div>
  )
}

export function AdminUsers() {
  const { session } = useAuth()
  const users = useLoad(api.users, [])
  const lb = useLoad(async () => {
    // Hit the bidding service several times to show which instance answered each call.
    const ports: string[] = []
    for (let i = 0; i < 6; i++) ports.push((await api.biddingInstance()).port)
    return ports
  }, [])

  async function remove(id: number, name: string) {
    if (!confirm(`Delete ${name}? This removes their account permanently.`)) return
    try {
      await api.deleteUser(id)
      users.reload()
    } catch (e) {
      alert(e instanceof Error ? e.message : 'Delete failed')
    }
  }

  return (
    <>
      <PageHead title="Users" sub="Everyone registered with the auth service." />
      {users.error && <Notice>{users.error}</Notice>}

      {users.loading && !users.data ? (
        <Loading />
      ) : (users.data ?? []).length === 0 ? (
        <Empty title="No users yet" />
      ) : (
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>ID</th>
                <th>Name</th>
                <th>Email</th>
                <th>Role</th>
                <th>Joined</th>
                <th aria-label="Actions" />
              </tr>
            </thead>
            <tbody>
              {users.data!.map((u) => (
                <tr key={u.userId}>
                  <td className="muted">{u.userId}</td>
                  <td className="strong">{u.name}</td>
                  <td>{u.email}</td>
                  <td><span className={`role-pill role-${u.role.toLowerCase()}`}>{u.role.charAt(0) + u.role.slice(1).toLowerCase()}</span></td>
                  <td>{formatDateTime(u.createdAt)}</td>
                  <td className="actions">
                    {u.userId !== session?.userId && (
                      <button className="btn btn-danger-ghost btn-sm" onClick={() => remove(u.userId, u.name)}>Delete</button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <section className="lb">
        <div>
          <h2 className="section-title">Bidding service instances</h2>
          <p className="page-sub">Six calls through the gateway. With a second instance on port 8093, the port alternates.</p>
        </div>
        {lb.error ? (
          <Notice>{lb.error}</Notice>
        ) : (
          <div className="lb-row">
            <ol className="lb-calls">
              {(lb.data ?? []).map((p, i) => (
                <li key={i} className={`lb-call lb-${p}`}>{p}</li>
              ))}
            </ol>
            <button className="btn btn-ghost btn-sm" onClick={() => lb.reload()}>Run again</button>
          </div>
        )}
      </section>
    </>
  )
}
