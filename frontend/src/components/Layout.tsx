import { NavLink, Outlet, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth'

const ROLE_LABEL = { SELLER: 'Seller', BIDDER: 'Bidder', ADMIN: 'Admin' } as const

export function Layout() {
  const { session, logout, is } = useAuth()
  const navigate = useNavigate()

  return (
    <div className="shell">
      <a className="skip" href="#main">Skip to content</a>
      <header className="topbar">
        <div className="topbar-inner">
          <NavLink to="/" className="wordmark" aria-label="BidVelocity home">
            <span className="wordmark-mark" aria-hidden>B</span>
            BidVelocity
          </NavLink>

          <nav className="nav" aria-label="Main">
            <NavLink to="/" end>Auctions</NavLink>
            {is('SELLER', 'ADMIN') && <NavLink to="/selling">Selling</NavLink>}
            {is('BIDDER', 'ADMIN') && <NavLink to="/bids">My bids</NavLink>}
            {session && <NavLink to="/payments">Payments</NavLink>}
            {is('ADMIN') && <NavLink to="/admin">Users</NavLink>}
          </nav>

          <div className="topbar-end">
            {session ? (
              <>
                <NavLink to="/account" className="who" title={session.email}>
                  <span className="avatar" aria-hidden>{session.name.slice(0, 1).toUpperCase()}</span>
                  <span className="who-text">
                    <span className="who-name">{session.name}</span>
                    <span className="who-role">{ROLE_LABEL[session.role]}</span>
                  </span>
                </NavLink>
                <button
                  className="btn btn-ghost btn-sm"
                  onClick={() => {
                    logout()
                    navigate('/login')
                  }}
                >
                  Sign out
                </button>
              </>
            ) : (
              <>
                <NavLink to="/login" className="btn btn-ghost btn-sm">Sign in</NavLink>
                <NavLink to="/register" className="btn btn-primary btn-sm">Create account</NavLink>
              </>
            )}
          </div>
        </div>
      </header>
      <main id="main" className="main">
        <Outlet />
      </main>
    </div>
  )
}
