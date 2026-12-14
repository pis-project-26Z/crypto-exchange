import { deleteWithCsrf, postWithCsrf } from './http'
import { buildQuery, type CursorPage } from './pagination'
import { TradeError } from './portfolio'

export type OrderType = 'LIMIT_BUY' | 'LIMIT_SELL' | 'OCO' | 'TRAILING_STOP'
export type OrderStatus = 'OPEN' | 'FILLED' | 'CANCELLED'
export type OrderFillTrigger = 'LIMIT' | 'TAKE_PROFIT' | 'STOP_LOSS' | 'TRAILING_STOP'

export type ConditionalOrder = {
  id: number
  symbol: string
  type: OrderType
  targetPrice: number | null
  stopPrice: number | null
  trailPercent: number | null
  peakPrice: number | null
  quantity: number
  reservedCash: number
  reservedQuantity: number
  status: OrderStatus
  filledTrigger: OrderFillTrigger | null
  filledPrice: number | null
  tradeId: number | null
  createdAt: string
  filledAt: string | null
}

export type OrderRequest = {
  symbol: string
  type: OrderType
  targetPrice?: number
  stopPrice?: number
  trailPercent?: number
  quantity?: number
  amount?: number
}

export type OrdersQuery = {
  symbol?: string
  status?: OrderStatus
  cursor?: string
  limit?: number
}

export async function fetchOrdersPage(query: OrdersQuery = {}): Promise<CursorPage<ConditionalOrder>> {
  const url = `/api/orders${buildQuery(query)}`
  const response = await fetch(url)
  if (!response.ok) {
    throw new Error(`Unexpected response ${response.status} from ${url}`)
  }
  return response.json()
}

export async function fetchOrders(symbol?: string): Promise<ConditionalOrder[]> {
  const list = await fetchOrdersPage({ symbol })
  return list.data
}

export async function createOrder(request: OrderRequest): Promise<ConditionalOrder> {
  const response = await postWithCsrf('/api/orders', {
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
  })
  if (response.ok) {
    return response.json()
  }
  const error = await response.json().catch(() => null)
  throw new TradeError(error?.code ?? 'UNKNOWN', error?.message ?? `Unexpected response ${response.status}`)
}

export async function cancelOrder(orderId: number): Promise<void> {
  const response = await deleteWithCsrf(`/api/orders/${orderId}`)
  if (response.ok) {
    return
  }
  const error = await response.json().catch(() => null)
  throw new TradeError(error?.code ?? 'UNKNOWN', error?.message ?? `Unexpected response ${response.status}`)
}
