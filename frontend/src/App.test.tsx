import { act, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { fetchAlertsPage } from './api/alerts'
import { fetchCurrentUser, logout } from './api/auth'
import { fetchOrdersPage } from './api/orders'
import { fetchTradesPage } from './api/portfolio'
import App from './App'
import { FakeEventSource } from './test/FakeEventSource'

const emptyPage = { data: [], page: { limit: 20, hasMore: false, nextCursor: null } }

vi.mock('./api/auth', () => ({ fetchCurrentUser: vi.fn(), login: vi.fn(), logout: vi.fn(), register: vi.fn() }))
vi.mock('./api/prices', () => ({ fetchHistory: vi.fn().mockResolvedValue([]) }))
vi.mock('./api/orders', () => ({
  fetchOrdersPage: vi.fn().mockResolvedValue({ data: [], page: { limit: 20, hasMore: false, nextCursor: null } }),
  fetchOrders: vi.fn().mockResolvedValue([]),
  createOrder: vi.fn(),
  cancelOrder: vi.fn(),
}))
vi.mock('./api/alerts', () => ({
  fetchAlertsPage: vi.fn().mockResolvedValue({ data: [], page: { limit: 20, hasMore: false, nextCursor: null } }),
  fetchAlerts: vi.fn().mockResolvedValue([]),
  createAlert: vi.fn(),
  deleteAlert: vi.fn(),
}))
vi.mock('./api/portfolio', () => ({
  fetchPortfolio: vi.fn().mockResolvedValue({ cash: 90000, reservedCash: 0, holdings: [{ symbol: 'BTCUSDT', quantity: 0.1, reservedQuantity: 0, averagePrice: 60000 }] }),
  fetchTradesPage: vi.fn().mockResolvedValue({ data: [], page: { limit: 20, hasMore: false, nextCursor: null } }),
  fetchTrades: vi.fn().mockResolvedValue([]),
  createTrade: vi.fn(),
  TradeError: class extends Error {},
}))

// React may show the page before it runs the effect that opens the stream, so wait for the stream first
async function emitPrices() {
  await waitFor(() =>
    expect(FakeEventSource.instances.some((instance) => instance.url === '/api/prices/stream')).toBe(true),
  )
  const stream = FakeEventSource.instances.find((instance) => instance.url === '/api/prices/stream')!
  act(() => {
    stream.onopen?.()
    stream.emit('price', { symbol: 'BTCUSDT', price: 61000, time: '2026-12-04T12:00:00Z' })
    stream.emit('price', { symbol: 'ETHUSDT', price: 1650, time: '2026-12-04T12:00:00Z' })
    stream.emit('price', { symbol: 'BTCUSDT', price: 62000, time: '2026-12-04T12:00:00.500Z' })
  })
}

beforeEach(() => {
  window.location.hash = ''
  window.localStorage.clear()
  FakeEventSource.instances = []
  vi.stubGlobal('EventSource', FakeEventSource)
})

afterEach(() => {
  vi.unstubAllGlobals()
  vi.mocked(fetchCurrentUser).mockReset()
  vi.mocked(fetchTradesPage).mockReset().mockResolvedValue(emptyPage)
  vi.mocked(fetchOrdersPage).mockReset().mockResolvedValue(emptyPage)
  vi.mocked(fetchAlertsPage).mockReset().mockResolvedValue(emptyPage)
})

describe('App', () => {
  it('shows the login form without a session and switches to registration', async () => {
    vi.mocked(fetchCurrentUser).mockResolvedValue(null)
    render(<App />)
    expect(await screen.findByRole('heading', { name: 'Log in' })).toBeTruthy()

    fireEvent.click(screen.getByRole('button', { name: 'Create one' }))

    expect(screen.getByRole('heading', { name: 'Create account' })).toBeTruthy()
  })

  it('shows one tab per currency and the first market by default', async () => {
    vi.mocked(fetchCurrentUser).mockResolvedValue({ id: 1, email: 'dev@example.com' })
    render(<App />)
    await screen.findByText('dev@example.com')

    await emitPrices()

    expect(screen.getByRole('img', { name: 'Live prices' })).toBeTruthy()
    const tabs = screen.getAllByRole('button').filter((button) => button.className === 'tab')
    expect(tabs.map((tab) => tab.getAttribute('aria-label'))).toEqual(['BTC', 'ETH'])
    expect(tabs[0].textContent).toContain('$62,000.00')
    expect(screen.getByRole('region', { name: 'Bitcoin (BTC)' })).toBeTruthy()
    expect(screen.getByText(/You hold 0.1 BTC/)).toBeTruthy()

    fireEvent.click(screen.getByRole('button', { name: 'ETH' }))

    expect(screen.getByRole('region', { name: 'Ethereum (ETH)' })).toBeTruthy()
    expect(window.location.hash).toBe('#/market/ETHUSDT')
  })

  it('shows market USD and toggleable asset balances on market tabs and opens the portfolio with total value', async () => {
    vi.mocked(fetchCurrentUser).mockResolvedValue({ id: 1, email: 'dev@example.com' })
    render(<App />)
    const account = await screen.findByRole('button', { name: /dev@example.com/ })
    await emitPrices()

    const balances = screen.getByRole('group', { name: 'BTC market balances' })
    expect(balances.textContent).toContain('$90,000.00')
    const toggle = screen.getByRole('button', { name: 'BTC balance, switch to USD' })
    expect(toggle.textContent).toContain('0.1 BTC')
    expect(account.textContent).toContain('Portfolio')

    fireEvent.click(toggle)
    expect(screen.getByRole('button', { name: 'BTC balance, switch to BTC' }).textContent).toContain('$6,200.00')
    expect(window.localStorage.getItem('cryptoexchange.holdingDisplayMode')).toBe('usd')

    // Selected USD mode persists when switching to ETH
    fireEvent.click(screen.getByRole('button', { name: 'ETH' }))
    expect(screen.getByRole('button', { name: 'ETH balance, switch to ETH' }).textContent).toContain('$0.00')

    fireEvent.click(account)

    expect(account.textContent).toContain('$96,200.00')
    expect(screen.getByRole('region', { name: 'Portfolio value' }).textContent).toContain('$96,200.00')
    expect(screen.getByRole('heading', { name: 'Trade history' })).toBeTruthy()
    expect(window.location.hash).toBe('#/portfolio')
  })

  it('goes back to the login form after logging out', async () => {
    vi.mocked(fetchCurrentUser).mockResolvedValue({ id: 1, email: 'dev@example.com' })
    vi.mocked(logout).mockResolvedValue()
    render(<App />)

    fireEvent.click(await screen.findByRole('button', { name: 'Log out' }))

    expect(await screen.findByRole('heading', { name: 'Log in' })).toBeTruthy()
    expect(FakeEventSource.instances.every((instance) => instance.closed)).toBe(true)
  })

  it('shows toast notifications when an order fills or a price alert triggers', async () => {
    vi.mocked(fetchCurrentUser).mockResolvedValue({ id: 1, email: 'dev@example.com' })
    render(<App />)
    await screen.findByText('dev@example.com')

    await waitFor(() =>
      expect(FakeEventSource.instances.some((instance) => instance.url === '/api/notifications/stream')).toBe(true),
    )
    const notifications = FakeEventSource.instances.find((instance) => instance.url === '/api/notifications/stream')!

    act(() => {
      notifications.emit('order_filled', {
        orderId: 4,
        tradeId: 10,
        symbol: 'BTCUSDT',
        orderType: 'OCO',
        trigger: 'TAKE_PROFIT',
        side: 'SELL',
        quantity: 0.1,
        price: 65000,
        realizedProfit: 493.5,
        time: '2026-12-04T12:05:00Z',
      })
      notifications.emit('price_alert', {
        alertId: 2,
        symbol: 'SOLUSDT',
        condition: 'BELOW',
        targetPrice: 150,
        triggeredPrice: 149.5,
        time: '2026-12-04T12:06:00Z',
      })
    })

    expect(screen.getByText('Take-Profit filled (OCO)')).toBeTruthy()
    expect(screen.getByText('Sold 0.1 BTC at $65,000.00')).toBeTruthy()
    expect(screen.getByText('Price alert: SOL')).toBeTruthy()
    expect(screen.getByText('SOL reached $149.50 (≤ $150.00)')).toBeTruthy()

    fireEvent.click(screen.getAllByRole('button', { name: 'Dismiss notification' })[0])
    expect(screen.queryByText('Take-Profit filled (OCO)')).toBeNull()
  })

  it('requests browser notification permission when toggling browser alerts on and off', async () => {
    const requestPermission = vi.fn().mockResolvedValue('granted')
    vi.stubGlobal('Notification', { permission: 'default', requestPermission })
    vi.mocked(fetchCurrentUser).mockResolvedValue({ id: 1, email: 'dev@example.com' })
    render(<App />)
    await screen.findByText('dev@example.com')
    await emitPrices()

    fireEvent.click(screen.getByRole('button', { name: 'Price alerts (0)' }))
    fireEvent.click(screen.getByRole('button', { name: 'Enable browser alerts' }))

    await waitFor(() => expect(screen.getByRole('button', { name: 'Browser alerts: On' })).toBeTruthy())
    expect(requestPermission).toHaveBeenCalled()

    fireEvent.click(screen.getByRole('button', { name: 'Browser alerts: On' }))
    expect(screen.getByRole('button', { name: 'Enable browser alerts' })).toBeTruthy()
  })

  it('paginates trades, orders and alerts via cursor Load more buttons', async () => {
    vi.mocked(fetchCurrentUser).mockResolvedValue({ id: 1, email: 'dev@example.com' })
    vi.mocked(fetchOrdersPage).mockImplementation(async (query) => {
      if (query?.status === 'OPEN') {
        return emptyPage
      }
      if (query?.cursor === 'ord-cur-1') {
        return {
          data: [
            {
              id: 2, symbol: 'BTCUSDT', type: 'LIMIT_BUY', targetPrice: 57000, stopPrice: null, trailPercent: null,
              peakPrice: null, quantity: 0.1, reservedCash: 0, reservedQuantity: 0, status: 'CANCELLED',
              filledTrigger: null, filledPrice: null, tradeId: null, createdAt: '2026-12-04T11:00:00Z', filledAt: null,
            },
          ],
          page: { limit: 20, hasMore: false, nextCursor: null },
        }
      }
      return {
        data: [
          {
            id: 1, symbol: 'BTCUSDT', type: 'LIMIT_BUY', targetPrice: 58000, stopPrice: null, trailPercent: null,
            peakPrice: null, quantity: 0.1, reservedCash: 0, reservedQuantity: 0, status: 'CANCELLED',
            filledTrigger: null, filledPrice: null, tradeId: null, createdAt: '2026-12-04T12:00:00Z', filledAt: null,
          },
        ],
        page: { limit: 20, hasMore: true, nextCursor: 'ord-cur-1' },
      }
    })
    vi.mocked(fetchAlertsPage).mockImplementation(async (query) => {
      if (query?.status === 'ACTIVE') {
        return emptyPage
      }
      if (query?.cursor === 'al-cur-1') {
        return {
          data: [
            {
              id: 20, symbol: 'BTCUSDT', condition: 'BELOW', targetPrice: 54000, status: 'TRIGGERED',
              triggeredPrice: 53900, createdAt: '2026-12-04T11:00:00Z', triggeredAt: '2026-12-04T11:05:00Z',
            },
          ],
          page: { limit: 20, hasMore: false, nextCursor: null },
        }
      }
      return {
        data: [
          {
            id: 10, symbol: 'BTCUSDT', condition: 'ABOVE', targetPrice: 65000, status: 'TRIGGERED',
            triggeredPrice: 65100, createdAt: '2026-12-04T12:00:00Z', triggeredAt: '2026-12-04T12:05:00Z',
          },
        ],
        page: { limit: 20, hasMore: true, nextCursor: 'al-cur-1' },
      }
    })
    vi.mocked(fetchTradesPage).mockImplementation(async (query) => {
      if (query?.cursor === 'tr-cur-1') {
        return {
          data: [
            {
              id: 2, symbol: 'ETHUSDT', side: 'BUY', quantity: 1, price: 3000, value: 3000, fee: 3,
              realizedProfit: null, executedAt: '2026-12-04T11:00:00Z',
            },
          ],
          page: { limit: 20, hasMore: false, nextCursor: null },
        }
      }
      return {
        data: [
          {
            id: 1, symbol: 'BTCUSDT', side: 'BUY', quantity: 0.1, price: 60000, value: 6000, fee: 6,
            realizedProfit: null, executedAt: '2026-12-04T12:00:00Z',
          },
        ],
        page: { limit: 20, hasMore: true, nextCursor: 'tr-cur-1' },
      }
    })

    render(<App />)
    await screen.findByText('dev@example.com')
    await emitPrices()

    fireEvent.click(await screen.findByRole('button', { name: 'Load more orders' }))
    expect(await screen.findByText('≤ $57,000.00')).toBeTruthy()

    fireEvent.click(screen.getByRole('button', { name: 'Price alerts (0)' }))
    fireEvent.click(await screen.findByRole('button', { name: 'Load more alerts' }))
    expect(await screen.findByText('Triggered @ $53,900.00')).toBeTruthy()

    fireEvent.click(screen.getByRole('button', { name: /dev@example.com/ }))
    fireEvent.click(await screen.findByRole('button', { name: 'Load more trades' }))
    expect(await screen.findByText('Ethereum (ETH)')).toBeTruthy()
  })
})
