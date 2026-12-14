import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createAlert, deleteAlert } from '../api/alerts'
import { cancelOrder } from '../api/orders'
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
})
