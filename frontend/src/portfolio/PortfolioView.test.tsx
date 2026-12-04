import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { PortfolioView } from './PortfolioView'

describe('PortfolioView', () => {
  it('shows the total value and splits it into cash and currencies', () => {
    render(
      <PortfolioView
        portfolio={{ cash: 75000, holdings: [{ symbol: 'BTCUSDT', quantity: 0.5, averagePrice: 48000 }] }}
        trades={[]}
        prices={{ BTCUSDT: 50000 }}
        onLogout={vi.fn()}
      />,
    )

    expect(screen.getByRole('region', { name: 'Portfolio value' }).textContent).toContain('$100,000.00')
    const legend = screen.getAllByRole('listitem').map((item) => item.textContent)
    expect(legend).toEqual(['Cash$75,000.0075.00%', 'BTC$25,000.0025.00%'])
  })

  it('logs out from the portfolio page', () => {
    const onLogout = vi.fn()
    render(<PortfolioView portfolio={{ cash: 100000, holdings: [] }} trades={[]} prices={{}} onLogout={onLogout} />)

    fireEvent.click(screen.getByRole('button', { name: 'Log out' }))

    expect(onLogout).toHaveBeenCalled()
  })

  it('waits for the portfolio to load', () => {
    render(<PortfolioView portfolio={null} trades={[]} prices={{}} onLogout={vi.fn()} />)

    expect(screen.getByText('Loading your portfolio…')).toBeTruthy()
  })
})
