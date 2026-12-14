import { postWithCsrf } from './http'
import { buildQuery, type CursorPage } from './pagination'

export type TradeSide = 'BUY' | 'SELL'

export type Holding = {
  symbol: string
  quantity: number
  reservedQuantity?: number
  averagePrice: number
}

export type Portfolio = {
  cash: number
  reservedCash?: number
  holdings: Holding[]
}

export type Trade = {
  id: number
  symbol: string
  side: TradeSide
  quantity: number
  price: number
  value: number
  fee: number
  realizedProfit: number | null
  executedAt: string
}

export type TradeRequest = {
  symbol: string
  side: TradeSide
  quantity?: number
  amount?: number
}

export class TradeError extends Error {
  readonly code: string

  constructor(code: string, message: string) {
    super(message)
    this.code = code
  }
}

async function getJson<T>(url: string): Promise<T> {
  const response = await fetch(url)
  if (!response.ok) {
    throw new Error(`Unexpected response ${response.status} from ${url}`)
  }
  return response.json()
}

export type TradesQuery = {
  symbol?: string
  side?: TradeSide
  cursor?: string
  limit?: number
}

export function fetchPortfolio(): Promise<Portfolio> {
  return getJson('/api/portfolio')
}

export function fetchTradesPage(query: TradesQuery = {}): Promise<CursorPage<Trade>> {
  return getJson(`/api/trades${buildQuery(query)}`)
}

export async function fetchTrades(query: TradesQuery = {}): Promise<Trade[]> {
  const list = await fetchTradesPage(query)
  return list.data
}

export async function createTrade(request: TradeRequest): Promise<Trade> {
  const response = await postWithCsrf('/api/trades', {
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
  })
  if (response.ok) {
    return response.json()
  }
  const error = await response.json().catch(() => null)
  throw new TradeError(error?.code ?? 'UNKNOWN', error?.message ?? `Unexpected response ${response.status}`)
}
