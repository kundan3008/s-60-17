import { StrictMode, type ReactNode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Navigate, Route, Routes, useLocation } from 'react-router-dom'
import type { Role } from './api'
import { AuthProvider, useAuth } from './auth'
import { Layout } from './components/Layout'
import { Login, Register } from './pages/Auth'
import { Auctions } from './pages/Auctions'
import { AuctionDetail } from './pages/AuctionDetail'
import { AuctionForm, Selling } from './pages/Selling'
import { MyBids } from './pages/MyBids'
import { Payments } from './pages/Payments'
import { Account, AdminUsers } from './pages/Account'
import { Empty } from './components/ui'
import './styles.css'

function Guard({ roles, children }: { roles?: Role[]; children: ReactNode }) {
  const { session } = useAuth()
  const location = useLocation()
  if (!session) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  if (roles && !roles.includes(session.role)) {
    return <Empty title="This page isn’t available for your role">Sign in with a different account to use it.</Empty>
  }
  return <>{children}</>
}

function Guest({ children }: { children: ReactNode }) {
  const { session } = useAuth()
  return session ? <Navigate to="/" replace /> : <>{children}</>
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route element={<Layout />}>
            <Route index element={<Auctions />} />
            <Route path="auctions/:id" element={<AuctionDetail />} />
            <Route path="login" element={<Guest><Login /></Guest>} />
            <Route path="register" element={<Guest><Register /></Guest>} />
            <Route path="selling" element={<Guard roles={['SELLER', 'ADMIN']}><Selling /></Guard>} />
            <Route path="selling/new" element={<Guard roles={['SELLER', 'ADMIN']}><AuctionForm /></Guard>} />
            <Route path="selling/:id/edit" element={<Guard roles={['SELLER', 'ADMIN']}><AuctionForm /></Guard>} />
            <Route path="bids" element={<Guard roles={['BIDDER', 'ADMIN']}><MyBids /></Guard>} />
            <Route path="payments" element={<Guard><Payments /></Guard>} />
            <Route path="account" element={<Guard><Account /></Guard>} />
            <Route path="admin" element={<Guard roles={['ADMIN']}><AdminUsers /></Guard>} />
            <Route path="*" element={<Empty title="Page not found" />} />
          </Route>
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  </StrictMode>,
)
