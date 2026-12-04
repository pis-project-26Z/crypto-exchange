import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { TradeHistory } from './TradeHistory'

describe('TradeHistory', () => {
  it('lists trades with their realized profit', () => {
    render(
      <TradeHistory
        trades={[
          { id: 2, symbol: 'BTCUSDT', side: 'SELL', quantity: 0.04, price: 60000, value: 2400, fee: 2.4, realizedProfit: -4.8, executedAt: '2026-12-04T12:05:00Z' },
          { id: 1, symbol: 'BTCUSDT', side: 'BUY', quantity: 0.1, price: 60000, value: 6000, fee: 6, realizedProfit: null, executedAt: '2026-12-04T12:00:00Z' },
        ]}
      />,
    )

    const rows = screen.getAllByRole('row')
    expect(rows).toHaveLength(3)
    expect(rows[1].textContent).toContain('Sell')
    expect(rows[1].textContent).toContain('-$4.80')
    expect(rows[2].textContent).toContain('Buy')
  })

  it('says when there are no trades', () => {
    render(<TradeHistory trades={[]} />)

    expect(screen.getByText('No trades yet.')).toBeTruthy()
  })
})
