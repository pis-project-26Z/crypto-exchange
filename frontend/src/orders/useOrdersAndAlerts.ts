import { useCallback, useEffect, useState } from 'react'
import { fetchAlertsPage, type AlertStatus, type PriceAlert } from '../api/alerts'
import { fetchOrdersPage, type ConditionalOrder, type OrderStatus } from '../api/orders'
import { fetchTradesPage, type Trade } from '../api/portfolio'
import { useCursorList } from '../api/useCursorList'

const PAGE_SIZE = 20
const OVERLAY_LIMIT = 100

export function useOrdersAndAlerts(symbol: string | null) {
  const [openOrders, setOpenOrders] = useState<ConditionalOrder[]>([])
  const [orderStatusFilter, setOrderStatusFilter] = useState<OrderStatus | undefined>(undefined)
  const [activeAlerts, setActiveAlerts] = useState<PriceAlert[]>([])
  const [alertStatusFilter, setAlertStatusFilter] = useState<AlertStatus | undefined>(undefined)
  const [marketTrades, setMarketTrades] = useState<Trade[]>([])
  const [version, setVersion] = useState(0)

  // Always keep active chart overlays (open orders, active alerts, recent symbol trades) complete
  useEffect(() => {
    if (!symbol) {
      return
    }
    let active = true
    Promise.all([
      fetchOrdersPage({ symbol, status: 'OPEN', limit: OVERLAY_LIMIT }),
      fetchAlertsPage({ symbol, status: 'ACTIVE', limit: OVERLAY_LIMIT }),
      fetchTradesPage({ symbol, limit: OVERLAY_LIMIT }),
    ])
      .then(([loadedOpenOrders, loadedActiveAlerts, loadedTrades]) => {
        if (active) {
          setOpenOrders(loadedOpenOrders.data)
          setActiveAlerts(loadedActiveAlerts.data)
          setMarketTrades(loadedTrades.data)
        }
      })
      .catch(() => undefined)
    return () => {
      active = false
    }
  }, [symbol, version])

  const fetchOrders = useCallback(
    (cursor: string | undefined) => {
      void version
      return fetchOrdersPage({ symbol: symbol ?? undefined, status: orderStatusFilter, cursor, limit: PAGE_SIZE })
    },
    [symbol, orderStatusFilter, version],
  )

  const fetchAlerts = useCallback(
    (cursor: string | undefined) => {
      void version
      return fetchAlertsPage({ symbol: symbol ?? undefined, status: alertStatusFilter, cursor, limit: PAGE_SIZE })
    },
    [symbol, alertStatusFilter, version],
  )

  const ordersPage = useCursorList(fetchOrders, symbol !== null)
  const alertsPage = useCursorList(fetchAlerts, symbol !== null)

  const reload = useCallback(() => setVersion((current) => current + 1), [])

  return {
    orders: ordersPage.items,
    openOrders,
    orderStatusFilter,
    setOrderStatusFilter,
    hasMoreOrders: ordersPage.hasMore,
    loadingMoreOrders: ordersPage.loadingMore,
    loadMoreOrders: ordersPage.loadMore,
    alerts: alertsPage.items,
    activeAlerts,
    alertStatusFilter,
    setAlertStatusFilter,
    hasMoreAlerts: alertsPage.hasMore,
    loadingMoreAlerts: alertsPage.loadingMore,
    loadMoreAlerts: alertsPage.loadMore,
    marketTrades,
    reload,
  }
}
