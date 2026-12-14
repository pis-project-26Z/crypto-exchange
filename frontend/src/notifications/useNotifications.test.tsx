import { act, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { FakeEventSource } from '../test/FakeEventSource'
import { ToastStack } from './ToastStack'
import { useNotifications } from './useNotifications'

function Harness({ browserNotifications = false }: { browserNotifications?: boolean }) {
  const { toasts, dismiss } = useNotifications({ browserNotifications })
  return <ToastStack toasts={toasts} onDismiss={dismiss} />
}

beforeEach(() => {
  vi.useFakeTimers()
  FakeEventSource.instances = []
  vi.stubGlobal('EventSource', FakeEventSource)
})

afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

describe('useNotifications', () => {
  it('formats toasts for all order triggers and price alert directions, fires browser notifications and auto-dismisses', () => {
    const notificationSpy = vi.fn()
    class FakeNotification {
      static permission = 'granted'
      constructor(title: string, options?: NotificationOptions) {
        notificationSpy(title, options)
      }
    }
    vi.stubGlobal('Notification', FakeNotification)

    render(<Harness browserNotifications />)
    const stream = FakeEventSource.instances[0]

    act(() => {
      stream.emit('order_filled', {
        orderId: 1, tradeId: 1, symbol: 'BTCUSDT', orderType: 'LIMIT_BUY', trigger: 'LIMIT', side: 'BUY',
        quantity: 0.1, price: 58000, realizedProfit: null, time: '2026-12-04T12:00:00Z',
      })
      stream.emit('order_filled', {
        orderId: 2, tradeId: 2, symbol: 'BTCUSDT', orderType: 'LIMIT_SELL', trigger: 'LIMIT', side: 'SELL',
        quantity: 0.1, price: 62000, realizedProfit: 390, time: '2026-12-04T12:01:00Z',
      })
      stream.emit('order_filled', {
        orderId: 3, tradeId: 3, symbol: 'BTCUSDT', orderType: 'OCO', trigger: 'STOP_LOSS', side: 'SELL',
        quantity: 0.1, price: 55000, realizedProfit: -300, time: '2026-12-04T12:02:00Z',
      })
      stream.emit('order_filled', {
        orderId: 4, tradeId: 4, symbol: 'ETHUSDT', orderType: 'TRAILING_STOP', trigger: 'TRAILING_STOP', side: 'SELL',
        quantity: 1, price: 3800, realizedProfit: 500, time: '2026-12-04T12:03:00Z',
      })
      stream.emit('price_alert', {
        alertId: 5, symbol: 'BTCUSDT', condition: 'ABOVE', targetPrice: 70000, triggeredPrice: 70100,
        time: '2026-12-04T12:04:00Z',
      })
    })

    expect(screen.getByText('Limit Buy filled')).toBeTruthy()
    expect(screen.getByText('Limit Sell filled')).toBeTruthy()
    expect(screen.getByText('Stop-Loss filled (OCO)')).toBeTruthy()
    expect(screen.getByText('Trailing Stop filled')).toBeTruthy()
    expect(screen.getByText('Price alert: BTC')).toBeTruthy()
    expect(screen.getByText('BTC reached $70,100.00 (≥ $70,000.00)')).toBeTruthy()
    expect(notificationSpy).toHaveBeenCalledTimes(5)

    act(() => {
      vi.advanceTimersByTime(9000)
    })
    expect(screen.queryByRole('region', { name: 'Notifications' })).toBeNull()
  })
})
