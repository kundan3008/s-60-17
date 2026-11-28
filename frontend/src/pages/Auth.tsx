import { useState, type FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { api, type Role } from '../api'
import { useAuth } from '../auth'
import { Notice } from '../components/ui'

function AuthFrame({ title, sub, children }: { title: string; sub: string; children: React.ReactNode }) {
  return (
    <div className="auth">
      <div className="auth-card">
        <h1>{title}</h1>
        <p className="page-sub">{sub}</p>
        {children}
      </div>
    </div>
  )
}

export function Login() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const registered = (location.state as { registered?: string } | null)?.registered
  const [email, setEmail] = useState(registered ?? '')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await login(email.trim(), password)
      const from = (location.state as { from?: string } | null)?.from
      navigate(from ?? '/', { replace: true })
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Sign in failed')
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthFrame title="Sign in" sub="Pick up where you left off: your lots, bids and payments.">
      {registered && <Notice tone="ok">Account created. Sign in with your new password.</Notice>}
      {error && <Notice>{error}</Notice>}
      <form onSubmit={submit} className="form">
        <label className="field">
          <span>Email</span>
          <input type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
        </label>
        <label className="field">
          <span>Password</span>
          <input type="password" autoComplete="current-password" required value={password} onChange={(e) => setPassword(e.target.value)} />
        </label>
        <button className="btn btn-primary btn-block" disabled={busy}>
          {busy ? 'Signing in…' : 'Sign in'}
        </button>
      </form>
      <p className="auth-alt">
        New here? <Link to="/register">Create an account</Link>
      </p>
    </AuthFrame>
  )
}

const ROLES: { value: Role; title: string; hint: string }[] = [
  { value: 'BIDDER', title: 'Bid', hint: 'Bid on live lots and pay for what you win' },
  { value: 'SELLER', title: 'Sell', hint: 'List items and close auctions' },
  { value: 'ADMIN', title: 'Admin', hint: 'Manage users, bids and payments' },
]

export function Register() {
  const navigate = useNavigate()
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [role, setRole] = useState<Role>('BIDDER')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await api.register({ name: name.trim(), email: email.trim(), password, role })
      navigate('/login', { state: { registered: email.trim() } })
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Registration failed')
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthFrame title="Create an account" sub="One account per role. You can create another later.">
      {error && <Notice>{error}</Notice>}
      <form onSubmit={submit} className="form">
        <fieldset className="roles">
          <legend>I want to</legend>
          {ROLES.map((r) => (
            <label key={r.value} className={`role ${role === r.value ? 'role-on' : ''}`}>
              <input type="radio" name="role" value={r.value} checked={role === r.value} onChange={() => setRole(r.value)} />
              <span className="role-title">{r.title}</span>
              <span className="role-hint">{r.hint}</span>
            </label>
          ))}
        </fieldset>
        <label className="field">
          <span>Full name</span>
          <input autoComplete="name" required minLength={2} maxLength={100} value={name} onChange={(e) => setName(e.target.value)} />
        </label>
        <label className="field">
          <span>Email</span>
          <input type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
        </label>
        <label className="field">
          <span>Password</span>
          <input type="password" autoComplete="new-password" required minLength={6} value={password} onChange={(e) => setPassword(e.target.value)} />
          <small>At least 6 characters</small>
        </label>
        <button className="btn btn-primary btn-block" disabled={busy}>
          {busy ? 'Creating account…' : 'Create account'}
        </button>
      </form>
      <p className="auth-alt">
        Already registered? <Link to="/login">Sign in</Link>
      </p>
    </AuthFrame>
  )
}
