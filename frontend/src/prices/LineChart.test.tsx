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
})
