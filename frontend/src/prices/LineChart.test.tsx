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
})
