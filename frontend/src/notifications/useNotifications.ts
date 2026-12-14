import { useCallback, useEffect, useRef, useState } from 'react'
import type { AlertCondition } from '../api/alerts'
import type { OrderFillTrigger, OrderType } from '../api/orders'
import type { TradeSide } from '../api/portfolio'
import { baseAsset, formatPrice } from '../prices/format'

export type OrderFilledEvent = {
  orderId: number
  tradeId: number
  symbol: string
  orderType: OrderType
  trigger: OrderFillTrigger
  side: TradeSide
  quantity: number
  price: number
  realizedProfit: number | null
  time: string
}

export type PriceAlertEvent = {
  alertId: number
  symbol: string
  condition: AlertCondition
  targetPrice: number
  triggeredPrice: number
  time: string
}

export type ToastItem = {
  id: string
  tone: 'order' | 'alert'
  title: string
  body: string
}

const AUTO_DISMISS_MS = 8000

function orderToastTitle(data: OrderFilledEvent): string {
  switch (data.trigger) {
    case 'TAKE_PROFIT':
      return 'Take-Profit filled (OCO)'
    case 'STOP_LOSS':
      return 'Stop-Loss filled (OCO)'
    case 'TRAILING_STOP':
      return 'Trailing Stop filled'
    case 'LIMIT':
      return data.side === 'BUY' ? 'Limit Buy filled' : 'Limit Sell filled'
  }
}

function formatQuantity(quantity: number): string {
  return quantity.toLocaleString('en-US', { maximumFractionDigits: 8 })
}

function sendBrowserNotification(title: string, body: string) {
  if (typeof Notification !== 'undefined' && Notification.permission === 'granted') {
    try {
      new Notification(title, { body })
    } catch {
      // Ignore environments where Notification constructor is restricted
    }
  }
}

type Options = {
  onOrderFilled?: (event: OrderFilledEvent) => void
  onPriceAlert?: (event: PriceAlertEvent) => void
  browserNotifications?: boolean
}

export function useNotifications({ onOrderFilled, onPriceAlert, browserNotifications = false }: Options = {}) {
  const [toasts, setToasts] = useState<ToastItem[]>([])
  const callbacksRef = useRef({ onOrderFilled, onPriceAlert, browserNotifications })

  useEffect(() => {
    callbacksRef.current = { onOrderFilled, onPriceAlert, browserNotifications }
  }, [onOrderFilled, onPriceAlert, browserNotifications])

  const dismiss = useCallback((id: string) => {
    setToasts((current) => current.filter((item) => item.id !== id))
  }, [])

  const pushToast = useCallback((toast: ToastItem) => {
    setToasts((current) => [...current.slice(-4), toast])
    setTimeout(() => {
      setToasts((current) => current.filter((item) => item.id !== toast.id))
    }, AUTO_DISMISS_MS)
  }, [])

  useEffect(() => {
    if (typeof EventSource === 'undefined') {
      return
    }
    const source = new EventSource('/api/notifications/stream')

    source.addEventListener('order_filled', (raw) => {
      const data = JSON.parse((raw as MessageEvent<string>).data) as OrderFilledEvent
      const asset = baseAsset(data.symbol)
      const title = orderToastTitle(data)
      const verb = data.side === 'BUY' ? 'Bought' : 'Sold'
      const body = `${verb} ${formatQuantity(data.quantity)} ${asset} at ${formatPrice(data.price)}`
      pushToast({ id: `order-${data.orderId}-${Date.now()}`, tone: 'order', title, body })
      if (callbacksRef.current.browserNotifications) {
        sendBrowserNotification(title, body)
      }
      callbacksRef.current.onOrderFilled?.(data)
    })

    source.addEventListener('price_alert', (raw) => {
      const data = JSON.parse((raw as MessageEvent<string>).data) as PriceAlertEvent
      const asset = baseAsset(data.symbol)
      const comparator = data.condition === 'ABOVE' ? '≥' : '≤'
      const title = `Price alert: ${asset}`
      const body = `${asset} reached ${formatPrice(data.triggeredPrice)} (${comparator} ${formatPrice(data.targetPrice)})`
      pushToast({ id: `alert-${data.alertId}-${Date.now()}`, tone: 'alert', title, body })
      if (callbacksRef.current.browserNotifications) {
        sendBrowserNotification(title, body)
      }
      callbacksRef.current.onPriceAlert?.(data)
    })

    return () => source.close()
  }, [pushToast])

  return { toasts, dismiss }
}
