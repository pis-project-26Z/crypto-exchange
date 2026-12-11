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

  it('shows the position in the currency', async () => {
    vi.mocked(fetchHistory).mockResolvedValue([])
    render(
      <MarketView
        symbol="BTCUSDT"
        livePoints={[{ time: 1, price: 61000 }]}
        portfolio={{ cash: 90000, holdings: [{ symbol: 'BTCUSDT', quantity: 0.1, averagePrice: 60000 }] }}
        onTraded={vi.fn()}
      />,
    )

    expect(screen.getByText(/You hold 0.1 BTC worth \$6,100.00/)).toBeTruthy()
    expect(screen.getByText(/Cash available: \$90,000.00/)).toBeTruthy()
  })
})
