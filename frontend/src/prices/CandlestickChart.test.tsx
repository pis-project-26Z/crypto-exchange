import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { CandlestickChart } from './CandlestickChart'
import type { ChartCandle } from './history'

const candles: ChartCandle[] = [
  { time: 60_000, closeTime: 120_000, open: 100, high: 105, low: 98, close: 104, volume: 12.5 },
  { time: 120_000, closeTime: 180_000, open: 104, high: 106, low: 99, close: 101, volume: 8.2 },
  { time: 180_000, closeTime: 240_000, open: 101, high: 103, low: 100, close: 102, volume: null },
]

describe('CandlestickChart', () => {
  it('waits for at least two candles before drawing', () => {
    render(<CandlestickChart candles={[candles[0]]} label="Bitcoin (BTC)" unit="BTC" />)

    expect(screen.getByText('Waiting for prices…')).toBeTruthy()
  })

  it('draws up and down candles along with volume bars for closed candles', () => {
    const { container } = render(<CandlestickChart candles={candles} label="Bitcoin (BTC)" unit="BTC" />)

    expect(container.querySelectorAll('g.candle')).toHaveLength(3)
    expect(container.querySelectorAll('g.candle.up')).toHaveLength(2)
    expect(container.querySelectorAll('g.candle.down')).toHaveLength(1)
    // Only the two historical candles carry volume; the in-progress candle has volume = null
    expect(container.querySelectorAll('rect.volume-bar')).toHaveLength(2)
  })

  it('shows OHLCV details in the tooltip on hover and hides them on leave', () => {
    const { container } = render(<CandlestickChart candles={candles} label="Bitcoin (BTC)" unit="BTC" />)
    const hitArea = screen.getByTestId('chart-hit-area')

    fireEvent.pointerMove(hitArea, { clientX: 0 })
    const tooltip = container.querySelector('.ohlc-tooltip')?.textContent ?? ''
    expect(tooltip).toContain('$100.00')
    expect(tooltip).toContain('$105.00')
    expect(tooltip).toContain('$98.00')
    expect(tooltip).toContain('$104.00')
    expect(tooltip).toContain('12.5 BTC')
    expect(screen.getByTestId('volume-pane').textContent).toContain('Volume (BTC) · 12.5 BTC')

    fireEvent.pointerLeave(hitArea)
    expect(container.querySelector('.ohlc-tooltip')).toBeNull()
  })

  it('draws the average buy line when provided', () => {
    render(<CandlestickChart candles={candles} label="Bitcoin (BTC)" unit="BTC" averageBuyPrice={102} />)

    expect(screen.getByTestId('avg-price-line').textContent).toContain('Avg $102.00')
  })

  it('handles flat candles without NaN coordinates', () => {
    const flat: ChartCandle[] = [
      { time: 60_000, closeTime: 120_000, open: 50, high: 50, low: 50, close: 50, volume: 0 },
      { time: 120_000, closeTime: 180_000, open: 50, high: 50, low: 50, close: 50, volume: 0 },
    ]
    const { container } = render(<CandlestickChart candles={flat} label="Solana (SOL)" unit="SOL" />)

    const rects = Array.from(container.querySelectorAll('rect.body'))
    expect(rects).toHaveLength(2)
    for (const rect of rects) {
      expect(rect.getAttribute('y')).not.toBe('NaN')
      expect(rect.getAttribute('height')).not.toBe('NaN')
    }
  })

  it('draws clustered trade markers and lists trades in the hover tooltip', () => {
    const trades = [
      {
        id: 10,
        symbol: 'BTCUSDT',
        side: 'BUY' as const,
        quantity: 0.1,
        price: 101,
        value: 10.1,
        fee: 0.01,
        realizedProfit: null,
        executedAt: new Date(90_000).toISOString(),
      },
      {
        id: 11,
        symbol: 'BTCUSDT',
        side: 'BUY' as const,
        quantity: 0.2,
        price: 101.1,
        value: 20.22,
        fee: 0.02,
        realizedProfit: null,
        executedAt: new Date(91_000).toISOString(),
      },
    ]
    render(<CandlestickChart candles={candles} trades={trades} label="Bitcoin (BTC)" unit="BTC" />)

    const cluster = screen.getByRole('button', { name: '2 trades' })
    expect(cluster.textContent).toContain('×2')

    fireEvent.focus(cluster)
    const tooltip = screen.getByTestId('trade-tooltip').textContent ?? ''
    expect(tooltip).toContain('0.1 BTC @ $101.00')
    expect(tooltip).toContain('0.2 BTC @ $101.10')

    fireEvent.blur(cluster)
    expect(screen.queryByTestId('trade-tooltip')).toBeNull()
  })

  it('draws in-range price level overlays and skips out-of-range ones', () => {
    render(
      <CandlestickChart
        candles={candles}
        label="Bitcoin (BTC)"
        unit="BTC"
        priceLevels={[
          { id: 'tp', price: 105.9, label: 'TP $105.90', tone: 'buy' },
          { id: 'sl', price: 100, label: 'SL $100.00', tone: 'sell' },
          { id: 'far', price: 200, label: 'Alert $200.00', tone: 'alert' },
        ]}
      />,
    )

    const levels = screen.getAllByTestId('price-level-line')
    expect(levels).toHaveLength(2)
    expect(levels[0].textContent).toContain('TP $105.90')
    expect(levels[1].textContent).toContain('SL $100.00')
  })
})
