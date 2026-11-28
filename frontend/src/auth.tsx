import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { api, loadSession, saveSession, setUnauthorizedHandler, type Role, type Session } from './api'

interface AuthState {
  session: Session | null
  login: (email: string, password: string) => Promise<Session>
  logout: () => void
  rename: (name: string) => void
  is: (...roles: Role[]) => boolean
}

const AuthContext = createContext<AuthState | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(() => loadSession())

  const logout = useCallback(() => {
    saveSession(null)
    setSession(null)
  }, [])

  useEffect(() => setUnauthorizedHandler(logout), [logout])

  const login = useCallback(async (email: string, password: string) => {
    const res = await api.login({ email, password })
    const s: Session = {
      token: res.token,
      userId: res.userId,
      name: res.name,
      email: res.email,
      role: res.role,
      expiresAt: Date.now() + res.expiresInMs,
    }
    saveSession(s)
    setSession(s)
    return s
  }, [])

  const rename = useCallback((name: string) => {
    setSession((s) => {
      if (!s) return s
      const next = { ...s, name }
      saveSession(next)
      return next
    })
  }, [])

  const value = useMemo<AuthState>(
    () => ({
      session,
      login,
      logout,
      rename,
      is: (...roles) => !!session && roles.includes(session.role),
    }),
    [session, login, logout, rename],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider')
  return ctx
}
