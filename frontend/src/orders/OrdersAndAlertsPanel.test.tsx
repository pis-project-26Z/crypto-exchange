import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createAlert, deleteAlert } from '../api/alerts'
import { cancelOrder } from '../api/orders'
import { TradeError } from '../api/portfolio'
import { OrdersAndAlertsPanel } from './OrdersAndAlertsPanel'

vi.mock('../api/orders', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../api/orders')>()),
  cancelOrder: vi.fn(),
}))

vi.mock('../api/alerts', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../api/alerts')>()),
  createAlert: vi.fn(),
  deleteAlert: vi.fn(),
}))

afterEach(() => {
  vi.mocked(cancelOrder).mockReset()
  vi.mocked(createAlert).mockReset()
  vi.mocked(deleteAlert).mockReset()
})

describe('OrdersAndAlertsPanel', () => {
  it('lists orders and cancels an open order', async () => {
    vi.mocked(cancelOrder).mockResolvedValue()
    const onChanged = vi.fn()
    render(
      <OrdersAndAlertsPanel
        symbol="BTCUSDT"
        orders={[
          {
            id: 7,
            symbol: 'BTCUSDT',
            type: 'OCO',
            targetPrice: 65000,
            stopPrice: 55000,
            trailPercent: null,
            peakPrice: null,
            quantity: 0.1,
            reservedCash: 0,
            reservedQuantity: 0.1,
            status: 'OPEN',
            filledTrigger: null,
            filledPrice: null,
            tradeId: null,
            createdAt: '2026-12-04T12:00:00Z',
            filledAt: null,
          },
        ]}
        alerts={[]}
        browserNotifications={false}
        onToggleBrowserNotifications={vi.fn()}
        onChanged={onChanged}
      />,
    )

    expect(screen.getByText('OCO (TP/SL)')).toBeTruthy()
    expect(screen.getByText('TP $65,000.00 / SL $55,000.00')).toBeTruthy()

    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }))

    await waitFor(() => expect(cancelOrder).toHaveBeenCalledWith(7))
    expect(onChanged).toHaveBeenCalled()
  })

  it('creates and deletes price alerts on the alerts tab', async () => {
    vi.mocked(createAlert).mockResolvedValue({
      id: 3,
      symbol: 'BTCUSDT',
      condition: 'BELOW',
      targetPrice: 55000,
      status: 'ACTIVE',
      triggeredPrice: null,
      createdAt: '2026-12-04T12:00:00Z',
      triggeredAt: null,
    })
    vi.mocked(deleteAlert).mockResolvedValue()
    const onChanged = vi.fn()
    render(
      <OrdersAndAlertsPanel
        symbol="BTCUSDT"
        orders={[]}
        alerts={[
          {
            id: 9,
            symbol: 'BTCUSDT',
            condition: 'ABOVE',
            targetPrice: 65000,
            status: 'ACTIVE',
            triggeredPrice: null,
            createdAt: '2026-12-04T12:00:00Z',
            triggeredAt: null,
          },
        ]}
        browserNotifications={false}
        onToggleBrowserNotifications={vi.fn()}
        onChanged={onChanged}
      />,
    )

    fireEvent.click(screen.getByRole('button', { name: 'Price alerts (1)' }))
    fireEvent.click(screen.getByRole('button', { name: 'Below ≤' }))
    fireEvent.change(screen.getByLabelText('Alert target price in USD'), { target: { value: '55000' } })
    fireEvent.submit(screen.getByRole('form', { name: 'BTC price alert' }))

    await waitFor(() =>
      expect(createAlert).toHaveBeenCalledWith({ symbol: 'BTCUSDT', condition: 'BELOW', targetPrice: 55000 }),
    )
    expect(screen.getByRole('status').textContent).toContain('$55,000.00')

    fireEvent.click(screen.getByRole('button', { name: 'Delete' }))
    await waitFor(() => expect(deleteAlert).toHaveBeenCalledWith(9))
  })

  it('displays all order types, triggered alerts, error messages and browser alerts toggle', async () => {
    vi.mocked(cancelOrder).mockRejectedValue(new TradeError('ORDER_NOT_OPEN', 'Not open'))
    vi.mocked(createAlert).mockRejectedValue(new TradeError('INVALID_ALERT', 'Bad target'))
    vi.mocked(deleteAlert).mockRejectedValue(new Error('network'))
    vi.stubGlobal('Notification', { permission: 'default' })
    const toggle = vi.fn()

    render(
      <OrdersAndAlertsPanel
        symbol="BTCUSDT"
        orders={[
          {
            id: 1, symbol: 'BTCUSDT', type: 'LIMIT_BUY', targetPrice: 58000, stopPrice: null, trailPercent: null,
            peakPrice: null, quantity: 0.1, reservedCash: 5805.8, reservedQuantity: 0, status: 'OPEN',
            filledTrigger: null, filledPrice: null, tradeId: null, createdAt: '2026-12-04T12:00:00Z', filledAt: null,
          },
          {
            id: 2, symbol: 'BTCUSDT', type: 'LIMIT_SELL', targetPrice: 65000, stopPrice: null, trailPercent: null,
            peakPrice: null, quantity: 0.1, reservedCash: 0, reservedQuantity: 0.1, status: 'CANCELLED',
            filledTrigger: null, filledPrice: null, tradeId: null, createdAt: '2026-12-04T12:01:00Z', filledAt: null,
          },
          {
            id: 3, symbol: 'BTCUSDT', type: 'TRAILING_STOP', targetPrice: null, stopPrice: 57000, trailPercent: 5,
            peakPrice: 60000, quantity: 0.1, reservedCash: 0, reservedQuantity: 0.1, status: 'FILLED',
            filledTrigger: 'TRAILING_STOP', filledPrice: 56900, tradeId: 12,
            createdAt: '2026-12-04T12:02:00Z', filledAt: '2026-12-04T12:05:00Z',
          },
        ]}
        alerts={[
          {
            id: 4, symbol: 'BTCUSDT', condition: 'BELOW', targetPrice: 55000, status: 'TRIGGERED',
            triggeredPrice: 54900, createdAt: '2026-12-04T12:00:00Z', triggeredAt: '2026-12-04T12:03:00Z',
          },
        ]}
        browserNotifications={false}
        onToggleBrowserNotifications={toggle}
        onChanged={vi.fn()}
      />,
    )

    expect(screen.getByText('≤ $58,000.00')).toBeTruthy()
    expect(screen.getByText('≥ $65,000.00')).toBeTruthy()
    expect(screen.getByText('-5% (stop $57,000.00)')).toBeTruthy()
    expect(screen.getByText('Trailing Stop @ $56,900.00')).toBeTruthy()
    expect(screen.getByText('Cancelled')).toBeTruthy()

    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }))
    expect((await screen.findByRole('alert')).textContent).toBe('This order can no longer be cancelled.')

    fireEvent.click(screen.getByRole('button', { name: 'Price alerts (0)' }))
    expect(screen.getByText('Triggered @ $54,900.00')).toBeTruthy()

    fireEvent.click(screen.getByRole('button', { name: 'Enable browser alerts' }))
    expect(toggle).toHaveBeenCalled()

    fireEvent.change(screen.getByLabelText('Alert target price in USD'), { target: { value: '0' } })
    fireEvent.submit(screen.getByRole('form', { name: 'BTC price alert' }))
    expect((await screen.findByRole('alert')).textContent).toBe('Enter a positive target price.')

    fireEvent.click(screen.getByRole('button', { name: 'Delete' }))
    expect((await screen.findByRole('alert')).textContent).toBe('The request could not be completed.')
    vi.unstubAllGlobals()
  })

  it('supports status filters and load more buttons for orders and alerts', () => {
    const onOrderFilter = vi.fn()
    const onAlertFilter = vi.fn()
    const onLoadMoreOrders = vi.fn()
    const onLoadMoreAlerts = vi.fn()

    render(
      <OrdersAndAlertsPanel
        symbol="BTCUSDT"
        orders={[
          {
            id: 1, symbol: 'BTCUSDT', type: 'LIMIT_BUY', targetPrice: 58000, stopPrice: null, trailPercent: null,
            peakPrice: null, quantity: 0.1, reservedCash: 5805.8, reservedQuantity: 0, status: 'OPEN',
            filledTrigger: null, filledPrice: null, tradeId: null, createdAt: '2026-12-04T12:00:00Z', filledAt: null,
          },
        ]}
        alerts={[
          {
            id: 2, symbol: 'BTCUSDT', condition: 'ABOVE', targetPrice: 65000, status: 'ACTIVE',
            triggeredPrice: null, createdAt: '2026-12-04T12:00:00Z', triggeredAt: null,
          },
        ]}
        openOrderCount={1}
        activeAlertCount={1}
        onOrderStatusFilterChange={onOrderFilter}
        onAlertStatusFilterChange={onAlertFilter}
        hasMoreOrders
        onLoadMoreOrders={onLoadMoreOrders}
        hasMoreAlerts
        onLoadMoreAlerts={onLoadMoreAlerts}
        browserNotifications={false}
        onToggleBrowserNotifications={vi.fn()}
        onChanged={vi.fn()}
      />,
    )

    fireEvent.click(screen.getByRole('button', { name: 'Filled' }))
    expect(onOrderFilter).toHaveBeenCalledWith('FILLED')

    fireEvent.click(screen.getByRole('button', { name: 'Load more orders' }))
    expect(onLoadMoreOrders).toHaveBeenCalled()

    fireEvent.click(screen.getByRole('button', { name: 'Price alerts (1)' }))
    fireEvent.click(screen.getByRole('button', { name: 'Triggered' }))
    expect(onAlertFilter).toHaveBeenCalledWith('TRIGGERED')

    fireEvent.click(screen.getByRole('button', { name: 'Load more alerts' }))
    expect(onLoadMoreAlerts).toHaveBeenCalled()
  })
})
