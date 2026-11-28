// Thin client for the BidVelocity API Gateway. Every path below is routed by the
// gateway to the matching microservice (auth / auction / bidding / payment).

export type Role = 'SELLER' | 'BIDDER' | 'ADMIN'
export type AuctionStatus = 'UPCOMING' | 'ACTIVE' | 'CLOSED' | 'CANCELLED'
export type BidStatus = 'ACCEPTED' | 'WITHDRAWN' | string
export type PaymentStatus = 'PENDING' | 'COMPLETED' | 'FAILED' | 'REFUNDED'

export interface Session {
  token: string
  userId: number
  name: string
  email: string
  role: Role
  expiresAt: number
}

export interface User {
  userId: number
  name: string
  email: string
  role: Role
  active: boolean
  createdAt: string
}

export interface Auction {
  auctionId: number
  itemName: string
  description: string | null
  startingPrice: number
  minIncrement: number
  currentHighestBid: number | null
  highestBidderId: number | null
  sellerId: number
  startTime: string
  endTime: string
  status: AuctionStatus
  createdAt: string
}

export interface AuctionInput {
  itemName: string
  description: string
  startingPrice: number
  minIncrement: number
  startTime: string
  endTime: string
}

export interface Bid {
  bidId: number
  auctionId: number
  userId: number
  bidderName: string
  bidAmount: number
  status: BidStatus
  bidTime: string
  handledByPort: string
}

export interface Payment {
  paymentId: number
  auctionId: number
  winnerId: number
  amount: number
  paymentStatus: PaymentStatus
  paymentMethod: string | null
  transactionRef: string | null
  paidAt: string | null
  createdAt: string
}

export class ApiError extends Error {
  status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

const SESSION_KEY = 'bidvelocity.session'

export function loadSession(): Session | null {
  try {
    const raw = localStorage.getItem(SESSION_KEY)
    if (!raw) return null
    const s = JSON.parse(raw) as Session
    return s.expiresAt > Date.now() ? s : null
  } catch {
    return null
  }
}

export function saveSession(s: Session | null) {
  if (s) localStorage.setItem(SESSION_KEY, JSON.stringify(s))
  else localStorage.removeItem(SESSION_KEY)
}

let onUnauthorized: () => void = () => {}
export function setUnauthorizedHandler(fn: () => void) {
  onUnauthorized = fn
}

const BASE = import.meta.env.VITE_API_BASE ?? ''

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const session = loadSession()
  const headers: Record<string, string> = {}
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (session) headers['Authorization'] = `Bearer ${session.token}`

  let res: Response
  try {
    res = await fetch(BASE + path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, 'Can’t reach the API gateway on port 8080. Check that the services are running.')
  }

  const text = await res.text()
  const data = text ? safeJson(text) : null

  if (!res.ok) {
    if (res.status === 401 && session) onUnauthorized()
    throw new ApiError(res.status, errorMessage(res.status, data))
  }
  return data as T
}

function safeJson(text: string): unknown {
  try {
    return JSON.parse(text)
  } catch {
    return text
  }
}

function errorMessage(status: number, data: unknown): string {
  if (data && typeof data === 'object' && 'message' in data && (data as { message: unknown }).message) {
    return String((data as { message: unknown }).message)
  }
  if (status === 503 || status === 502) return 'That service isn’t available yet. It may still be registering with Eureka.'
  if (status === 403) return 'Your role doesn’t allow this action.'
  if (status === 404) return 'Not found.'
  return `Request failed (${status}).`
}

export const api = {
  // auth-service
  register: (input: { name: string; email: string; password: string; role: Role }) =>
    request<User>('POST', '/api/auth/register', input),
  login: (input: { email: string; password: string }) =>
    request<Omit<Session, 'expiresAt'> & { expiresInMs: number }>('POST', '/api/auth/login', input),
  me: () => request<User>('GET', '/api/auth/me'),
  users: () => request<User[]>('GET', '/api/auth/users'),
  updateUser: (id: number, name: string) => request<User>('PUT', `/api/auth/users/${id}`, { name }),
  deleteUser: (id: number) => request<unknown>('DELETE', `/api/auth/users/${id}`),

  // auction-service
  auctions: () => request<Auction[]>('GET', '/api/auctions'),
  activeAuctions: () => request<Auction[]>('GET', '/api/auctions/active'),
  myAuctions: () => request<Auction[]>('GET', '/api/auctions/my'),
  auction: (id: number) => request<Auction>('GET', `/api/auctions/${id}`),
  createAuction: (input: AuctionInput) => request<Auction>('POST', '/api/auctions', input),
  updateAuction: (id: number, input: AuctionInput) => request<Auction>('PUT', `/api/auctions/${id}`, input),
  closeAuction: (id: number) => request<Auction>('POST', `/api/auctions/${id}/close`),
  cancelAuction: (id: number) => request<unknown>('DELETE', `/api/auctions/${id}`),

  // bidding-service
  bidsFor: (auctionId: number) => request<Bid[]>('GET', `/api/bids/auction/${auctionId}`),
  myBids: () => request<Bid[]>('GET', '/api/bids/my'),
  placeBid: (auctionId: number, bidAmount: number) => request<Bid>('POST', '/api/bids', { auctionId, bidAmount }),
  withdrawBid: (id: number) => request<Bid>('PUT', `/api/bids/${id}/withdraw`),
  biddingInstance: () => request<{ service: string; port: string }>('GET', '/api/bids/instance-info'),

  // payment-service
  myPayments: () => request<Payment[]>('GET', '/api/payments/my'),
  allPayments: () => request<Payment[]>('GET', '/api/payments'),
  pay: (auctionId: number, paymentMethod: string) =>
    request<Payment>('POST', '/api/payments/process', { auctionId, paymentMethod }),
  setPaymentStatus: (id: number, paymentStatus: PaymentStatus) =>
    request<Payment>('PUT', `/api/payments/${id}/status`, { paymentStatus }),
}
