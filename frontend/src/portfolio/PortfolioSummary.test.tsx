import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { PortfolioSummary } from './PortfolioSummary'

describe('PortfolioSummary', () => {
  it('values holdings at live prices and shows the profit', () => {
    render(
      <PortfolioSummary
        portfolio={{ cash: 94000, holdings: [{ symbol: 'BTCUSDT', quantity: 0.1, averagePrice: 60000 }] }}
        prices={{ BTCUSDT: 61000 }}
      />,
    )

    const cells = screen.getAllByRole('cell').map((cell) => cell.textContent)
    expect(cells[0]).toBe('Bitcoin (BTC)')
    expect(cells[4]).toContain('$6,100.00')
    expect(cells[5]).toContain('▲')
    expect(cells[5]).toContain('$100.00')
    expect(cells[5]).toContain('(1.67%)')
    expect(screen.getByText('Total').nextElementSibling?.textContent).toContain('$100,100.00')
  })

  it('says when there are no holdings', () => {
    render(<PortfolioSummary portfolio={{ cash: 100000, holdings: [] }} prices={{}} />)

    expect(screen.getByText('You do not hold any crypto yet.')).toBeTruthy()
  })

  it('shows a dash until the price arrives', () => {
    render(
      <PortfolioSummary
        portfolio={{ cash: 0, holdings: [{ symbol: 'SOLUSDT', quantity: 1, averagePrice: 70 }] }}
        prices={{}}
      />,
    )

    expect(screen.getAllByRole('cell')[3].textContent).toBe('–')
  })
})
