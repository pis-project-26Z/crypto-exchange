import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { fetchHistory } from './api/prices'
import { MarketView } from './MarketView'

vi.mock('./api/prices', () => ({ fetchHistory: vi.fn() }))

afterEach(() => vi.mocked(fetchHistory).mockReset())

describe('MarketView', () => {
  it('draws the history right away and reloads it for another range', async () => {
    vi.mocked(fetchHistory).mockResolvedValue([
      { openTime: '2026-12-04T12:00:00Z', open: 100, high: 100, low: 100, close: 100, volume: 1 },
      { openTime: '2026-12-04T12:01:00Z', open: 101, high: 101, low: 101, close: 101, volume: 1 },
    ])
    const { container } = render(<MarketView symbol="BTCUSDT" livePoints={[]} portfolio={null} onTraded={vi.fn()} />)

    await waitFor(() => expect(container.querySelector('path.line')).not.toBeNull())
    expect(fetchHistory).toHaveBeenLastCalledWith('BTCUSDT', 'HOUR')

    fireEvent.click(screen.getByRole('button', { name: '7D' }))

    await waitFor(() => expect(fetchHistory).toHaveBeenLastCalledWith('BTCUSDT', 'WEEK'))
    expect(screen.getByRole('button', { name: '7D' }).getAttribute('aria-pressed')).toBe('true')
  })

  it('shows the position in the currency and draws the average buy line on the chart', async () => {
    vi.mocked(fetchHistory).mockResolvedValue([
      { openTime: '2026-12-04T12:00:00Z', open: 59800, high: 60500, low: 59700, close: 60400, volume: 12.5 },
      { openTime: '2026-12-04T12:01:00Z', open: 60400, high: 61200, low: 60300, close: 61000, volume: 7.5 },
    ])
    render(
      <MarketView
        symbol="BTCUSDT"
        livePoints={[{ time: Date.parse('2026-12-04T12:02:10Z'), price: 61000 }]}
        portfolio={{ cash: 90000, holdings: [{ symbol: 'BTCUSDT', quantity: 0.1, averagePrice: 60000 }] }}
        onTraded={vi.fn()}
      />,
    )

    expect(screen.getByText(/You hold 0.1 BTC worth \$6,100.00/)).toBeTruthy()
    expect(screen.getByText(/Cash available: \$90,000.00/)).toBeTruthy()
    await waitFor(() => expect(screen.getByTestId('avg-price-line').textContent).toContain('Avg $60,000.00'))
    expect(screen.getByLabelText('Range statistics').textContent).toContain('$61,200.00')
    expect(screen.getByLabelText('Range statistics').textContent).toContain('$59,700.00')
    expect(screen.getByLabelText('Range statistics').textContent).toContain('20 BTC')
  })

  it('switches between line and candlestick charts', async () => {
    vi.mocked(fetchHistory).mockResolvedValue([
      { openTime: '2026-12-04T12:00:00Z', open: 100, high: 105, low: 98, close: 104, volume: 10 },
      { openTime: '2026-12-04T12:01:00Z', open: 104, high: 106, low: 101, close: 102, volume: 5 },
    ])
    const { container } = render(
      <MarketView
        symbol="BTCUSDT"
        livePoints={[]}
        portfolio={null}
        trades={[
          {
            id: 1,
            symbol: 'BTCUSDT',
            side: 'BUY',
            quantity: 0.25,
            price: 103,
            value: 25.75,
            fee: 0.03,
            realizedProfit: null,
            executedAt: '2026-12-04T12:01:20Z',
          },
        ]}
        onTraded={vi.fn()}
      />,
    )

    await waitFor(() => expect(container.querySelector('path.line')).not.toBeNull())
    expect(screen.getByRole('button', { name: 'Buy 0.25 BTC at $103.00' })).toBeTruthy()

    fireEvent.click(screen.getByRole('button', { name: 'Candles' }))

    expect(screen.getByRole('button', { name: 'Candles' }).getAttribute('aria-pressed')).toBe('true')
    expect(screen.getByTestId('candles-layer')).toBeTruthy()
    expect(screen.getByRole('button', { name: 'Buy 0.25 BTC at $103.00' })).toBeTruthy()
    expect(container.querySelector('path.line')).toBeNull()
  })

  it('draws price level lines on the chart for open Limit, OCO, Trailing Stop orders and active alerts', async () => {
    vi.mocked(fetchHistory).mockResolvedValue([
      { openTime: '2026-12-04T12:00:00Z', open: 55000, high: 66000, low: 54000, close: 55000, volume: 1 },
      { openTime: '2026-12-04T12:01:00Z', open: 55000, high: 66000, low: 54000, close: 66000, volume: 1 },
    ])
    render(
      <MarketView
        symbol="BTCUSDT"
        livePoints={[{ time: Date.parse('2026-12-04T12:02:10Z'), price: 61000 }]}
        portfolio={{ cash: 80000, reservedCash: 5805.8, holdings: [{ symbol: 'BTCUSDT', quantity: 0.2, reservedQuantity: 0.1, averagePrice: 60000 }] }}
        orders={[
          {
            id: 1, symbol: 'BTCUSDT', type: 'LIMIT_BUY', targetPrice: 58000, stopPrice: null, trailPercent: null,
            peakPrice: null, quantity: 0.1, reservedCash: 5805.8, reservedQuantity: 0, status: 'OPEN',
            filledTrigger: null, filledPrice: null, tradeId: null, createdAt: '2026-12-04T12:00:00Z', filledAt: null,
          },
          {
            id: 2, symbol: 'BTCUSDT', type: 'OCO', targetPrice: 64000, stopPrice: 56000, trailPercent: null,
            peakPrice: null, quantity: 0.05, reservedCash: 0, reservedQuantity: 0.05, status: 'OPEN',
            filledTrigger: null, filledPrice: null, tradeId: null, createdAt: '2026-12-04T12:00:00Z', filledAt: null,
          },
          {
            id: 3, symbol: 'BTCUSDT', type: 'TRAILING_STOP', targetPrice: null, stopPrice: 58800, trailPercent: 2,
            peakPrice: 60000, quantity: 0.05, reservedCash: 0, reservedQuantity: 0.05, status: 'OPEN',
            filledTrigger: null, filledPrice: null, tradeId: null, createdAt: '2026-12-04T12:00:00Z', filledAt: null,
          },
        ]}
        alerts={[
          {
            id: 4, symbol: 'BTCUSDT', condition: 'ABOVE', targetPrice: 62500, status: 'ACTIVE',
            triggeredPrice: null, createdAt: '2026-12-04T12:00:00Z', triggeredAt: null,
          },
        ]}
        onTraded={vi.fn()}
      />,
    )

    await waitFor(() => expect(screen.getAllByTestId('price-level-line')).toHaveLength(5))
    const texts = screen.getAllByTestId('price-level-line').map((el) => el.textContent)
    expect(texts).toContain('Limit Buy $58,000.00')
    expect(texts).toContain('TP $64,000.00')
    expect(texts).toContain('SL $56,000.00')
    expect(texts).toContain('Trail -2% · $59,780.00')
    expect(texts).toContain('Alert ≥ $62,500.00')
  })
})
