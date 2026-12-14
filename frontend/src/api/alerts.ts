import { deleteWithCsrf, postWithCsrf } from './http'
import { buildQuery, type CursorPage } from './pagination'
import { TradeError } from './portfolio'

export type AlertCondition = 'ABOVE' | 'BELOW'
export type AlertStatus = 'ACTIVE' | 'TRIGGERED'

export type PriceAlert = {
  id: number
  symbol: string
  condition: AlertCondition
  targetPrice: number
  status: AlertStatus
  triggeredPrice: number | null
  createdAt: string
  triggeredAt: string | null
}

export type PriceAlertRequest = {
  symbol: string
  condition: AlertCondition
  targetPrice: number
}

export type AlertsQuery = {
  symbol?: string
  status?: AlertStatus
  cursor?: string
  limit?: number
}

export async function fetchAlertsPage(query: AlertsQuery = {}): Promise<CursorPage<PriceAlert>> {
  const url = `/api/alerts${buildQuery(query)}`
  const response = await fetch(url)
  if (!response.ok) {
    throw new Error(`Unexpected response ${response.status} from ${url}`)
  }
  return response.json()
}

export async function fetchAlerts(symbol?: string): Promise<PriceAlert[]> {
  const list = await fetchAlertsPage({ symbol })
  return list.data
}

export async function createAlert(request: PriceAlertRequest): Promise<PriceAlert> {
  const response = await postWithCsrf('/api/alerts', {
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
  })
  if (response.ok) {
    return response.json()
  }
  const error = await response.json().catch(() => null)
  throw new TradeError(error?.code ?? 'UNKNOWN', error?.message ?? `Unexpected response ${response.status}`)
}

export async function deleteAlert(alertId: number): Promise<void> {
  const response = await deleteWithCsrf(`/api/alerts/${alertId}`)
  if (response.ok) {
    return
  }
  const error = await response.json().catch(() => null)
  throw new TradeError(error?.code ?? 'UNKNOWN', error?.message ?? `Unexpected response ${response.status}`)
}
