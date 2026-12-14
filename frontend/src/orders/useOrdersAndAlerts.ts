import { useCallback, useEffect, useState } from 'react'
import { fetchAlertsPage, type AlertStatus, type PriceAlert } from '../api/alerts'
import { fetchOrdersPage, type ConditionalOrder, type OrderStatus } from '../api/orders'
import { fetchTradesPage, type Trade } from '../api/portfolio'

const PAGE_SIZE = 20
const OVERLAY_LIMIT = 100

function appendUnique<T extends { id: number }>(existing: T[], incoming: T[]): T[] {
  const seen = new Set(existing.map((item) => item.id))
  return [...existing, ...incoming.filter((item) => !seen.has(item.id))]
}

export function useOrdersAndAlerts(symbol: string | null) {
  const [orders, setOrders] = useState<ConditionalOrder[]>([])
  const [openOrders, setOpenOrders] = useState<ConditionalOrder[]>([])
  const [orderStatusFilter, setOrderStatusFilter] = useState<OrderStatus | undefined>(undefined)
  const [nextOrdersCursor, setNextOrdersCursor] = useState<string | null>(null)
  const [hasMoreOrders, setHasMoreOrders] = useState(false)
  const [loadingMoreOrders, setLoadingMoreOrders] = useState(false)

  const [alerts, setAlerts] = useState<PriceAlert[]>([])
  const [activeAlerts, setActiveAlerts] = useState<PriceAlert[]>([])
  const [alertStatusFilter, setAlertStatusFilter] = useState<AlertStatus | undefined>(undefined)
  const [nextAlertsCursor, setNextAlertsCursor] = useState<string | null>(null)
  const [hasMoreAlerts, setHasMoreAlerts] = useState(false)
  const [loadingMoreAlerts, setLoadingMoreAlerts] = useState(false)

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

  useEffect(() => {
    if (!symbol) {
      return
    }
    let active = true
    fetchOrdersPage({ symbol, status: orderStatusFilter, limit: PAGE_SIZE })
      .then((page) => {
        if (active) {
          setOrders(page.data)
          setHasMoreOrders(page.page.hasMore)
          setNextOrdersCursor(page.page.nextCursor)
        }
      })
      .catch(() => undefined)
    return () => {
      active = false
    }
  }, [symbol, orderStatusFilter, version])

  useEffect(() => {
    if (!symbol) {
      return
    }
    let active = true
    fetchAlertsPage({ symbol, status: alertStatusFilter, limit: PAGE_SIZE })
      .then((page) => {
        if (active) {
          setAlerts(page.data)
          setHasMoreAlerts(page.page.hasMore)
          setNextAlertsCursor(page.page.nextCursor)
        }
      })
      .catch(() => undefined)
    return () => {
      active = false
    }
  }, [symbol, alertStatusFilter, version])

  const loadMoreOrders = useCallback(() => {
    if (!symbol || !nextOrdersCursor || loadingMoreOrders) {
      return
    }
    setLoadingMoreOrders(true)
    fetchOrdersPage({ symbol, status: orderStatusFilter, cursor: nextOrdersCursor, limit: PAGE_SIZE })
      .then((page) => {
        setOrders((current) => appendUnique(current, page.data))
        setHasMoreOrders(page.page.hasMore)
        setNextOrdersCursor(page.page.nextCursor)
      })
      .catch(() => undefined)
      .finally(() => setLoadingMoreOrders(false))
  }, [symbol, nextOrdersCursor, loadingMoreOrders, orderStatusFilter])

  const loadMoreAlerts = useCallback(() => {
    if (!symbol || !nextAlertsCursor || loadingMoreAlerts) {
      return
    }
    setLoadingMoreAlerts(true)
    fetchAlertsPage({ symbol, status: alertStatusFilter, cursor: nextAlertsCursor, limit: PAGE_SIZE })
      .then((page) => {
        setAlerts((current) => appendUnique(current, page.data))
        setHasMoreAlerts(page.page.hasMore)
        setNextAlertsCursor(page.page.nextCursor)
      })
      .catch(() => undefined)
      .finally(() => setLoadingMoreAlerts(false))
  }, [symbol, nextAlertsCursor, loadingMoreAlerts, alertStatusFilter])

  const reload = useCallback(() => setVersion((current) => current + 1), [])

  return {
    orders,
    openOrders,
    orderStatusFilter,
    setOrderStatusFilter,
    hasMoreOrders,
    loadingMoreOrders,
    loadMoreOrders,
    alerts,
    activeAlerts,
    alertStatusFilter,
    setAlertStatusFilter,
    hasMoreAlerts,
    loadingMoreAlerts,
    loadMoreAlerts,
    marketTrades,
    reload,
  }
}
