import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { LineChart } from './LineChart'

const points = [
  { time: 1_000, price: 100 },
  { time: 1_500, price: 102 },
  { time: 2_000, price: 101 },
]

describe('LineChart', () => {
  it('waits for at least two points before drawing', () => {
    render(<LineChart points={[points[0]]} label="Bitcoin (BTC)" />)

    expect(screen.getByText('Waiting for prices…')).toBeTruthy()
  })

  it('draws a line through all points', () => {
    const { container } = render(<LineChart points={points} label="Bitcoin (BTC)" />)

    const path = container.querySelector('path.line')?.getAttribute('d') ?? ''
    expect(path.match(/[ML]/g)).toHaveLength(3)
  })

  it('shows the nearest point on hover and hides it on leave', () => {
    const { container } = render(<LineChart points={points} label="Bitcoin (BTC)" />)
    const hitArea = screen.getByTestId('chart-hit-area')

    fireEvent.pointerMove(hitArea, { clientX: 10_000 })
    expect(container.querySelector('.tooltip')?.textContent).toMatch(/\$101\.00/)

    fireEvent.pointerLeave(hitArea)
    expect(container.querySelector('.tooltip')).toBeNull()
  })

  it('gives a flat line some vertical room', () => {
    const flat = [
      { time: 1_000, price: 50 },
      { time: 1_500, price: 50 },
    ]
    const { container } = render(<LineChart points={flat} label="Solana (SOL)" />)

    expect(container.querySelector('path.line')?.getAttribute('d')).not.toContain('NaN')
  })

  it('renders price level lines only when within the visible Y scale', () => {
    render(
      <LineChart
        points={points}
        label="Bitcoin (BTC)"
        priceLevels={[
          { id: 'order-1', label: 'Limit Buy $101.00', price: 101, tone: 'buy' },
          { id: 'alert-1', label: 'Alert ≥ $500.00', price: 500, tone: 'alert' },
        ]}
      />,
    )

    const levels = screen.getAllByTestId('price-level-line')
    expect(levels).toHaveLength(1)
    expect(levels[0].textContent).toContain('Limit Buy $101.00')
  })

  it('draws the average buy line when within range and pins an off-scale indicator when far away', () => {
    const { rerender } = render(<LineChart points={points} label="Bitcoin (BTC)" averageBuyPrice={101} />)

    expect(screen.getByTestId('avg-price-line').textContent).toContain('Avg $101.00')

    rerender(<LineChart points={points} label="Bitcoin (BTC)" averageBuyPrice={50} />)
    expect(screen.getByTestId('avg-price-offscale').textContent).toContain('▼ Avg $50.00')

    rerender(<LineChart points={points} label="Bitcoin (BTC)" averageBuyPrice={200} />)
    expect(screen.getByTestId('avg-price-offscale').textContent).toContain('▲ Avg $200.00')
  })

  it('renders volume bars with scale labels and shows hovered volume in the tooltip', () => {
    const candles = [
      { time: 1_000, closeTime: 1_500, open: 100, high: 102, low: 99, close: 102, volume: 12 },
      { time: 1_500, closeTime: 2_000, open: 102, high: 102, low: 100, close: 101, volume: 8 },
    ]
    const { container } = render(<LineChart points={points} candles={candles} label="Bitcoin (BTC)" unit="BTC" />)

    const volumePane = screen.getByTestId('volume-pane')
    expect(volumePane.textContent).toContain('Volume (BTC)')
    expect(volumePane.textContent).toContain('15 BTC')
    expect(volumePane.textContent).toContain('7.5')
    expect(volumePane.textContent).toContain('0')
    expect(container.querySelectorAll('rect.volume-bar')).toHaveLength(2)

    fireEvent.pointerMove(screen.getByTestId('chart-hit-area'), { clientX: 10_000 })
    expect(container.querySelector('.tooltip')?.textContent).toContain('Vol 8 BTC')
    expect(volumePane.textContent).toContain('· 8 BTC')
  })

  it('draws BUY and SELL trade markers and shows trade details on hover', () => {
    const trades = [
      {
        id: 1,
        symbol: 'BTCUSDT',
        side: 'BUY' as const,
        quantity: 0.05,
        price: 100.5,
        value: 5.025,
        fee: 0.005,
        realizedProfit: null,
        executedAt: new Date(1_200).toISOString(),
      },
      {
        id: 2,
        symbol: 'BTCUSDT',
        side: 'SELL' as const,
        quantity: 0.05,
        price: 101.8,
        value: 5.09,
        fee: 0.005,
        realizedProfit: 0.06,
        executedAt: new Date(1_800).toISOString(),
      },
    ]
    const { container } = render(<LineChart points={points} trades={trades} label="Bitcoin (BTC)" unit="BTC" />)

    expect(screen.getByTestId('trade-markers-layer')).toBeTruthy()
    expect(container.querySelectorAll('g.trade-marker.buy')).toHaveLength(1)
    expect(container.querySelectorAll('g.trade-marker.sell')).toHaveLength(1)

    const sellMarker = screen.getByRole('button', { name: 'Sell 0.05 BTC at $101.80' })
    fireEvent.pointerEnter(sellMarker)
    const tooltip = screen.getByTestId('trade-tooltip').textContent ?? ''
    expect(tooltip).toContain('SELL')
    expect(tooltip).toContain('0.05 BTC @ $101.80')
    expect(tooltip).toContain('+$0.06')

    fireEvent.pointerLeave(sellMarker)
    expect(screen.queryByTestId('trade-tooltip')).toBeNull()
  })
})
