import { useCallback, useEffect, useState } from 'react'
import { fetchAlerts, type PriceAlert } from '../api/alerts'
import { fetchOrders, type ConditionalOrder } from '../api/orders'

export function useOrdersAndAlerts() {
  const [orders, setOrders] = useState<ConditionalOrder[]>([])
  const [alerts, setAlerts] = useState<PriceAlert[]>([])
  const [version, setVersion] = useState(0)

  useEffect(() => {
    let active = true
    Promise.all([fetchOrders(), fetchAlerts()])
      .then(([loadedOrders, loadedAlerts]) => {
        if (active) {
          setOrders(loadedOrders)
          setAlerts(loadedAlerts)
        }
      })
      .catch(() => undefined)
    return () => {
      active = false
    }
  }, [version])

  const reload = useCallback(() => setVersion((current) => current + 1), [])
  return { orders, alerts, reload }
}
