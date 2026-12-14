import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { MarketBalance } from './MarketBalance'

const portfolio = {
  cash: 90000,
  reservedCash: 500,
  holdings: [{ symbol: 'BTCUSDT', quantity: 0.15, reservedQuantity: 0.05, averagePrice: 60000 }],
}

describe('MarketBalance', () => {
  it('shows available USD and base asset balance with reservation tooltips in asset mode', () => {
    const onToggle = vi.fn()
    render(
      <MarketBalance
        symbol="BTCUSDT"
        portfolio={portfolio}
        latestPrice={62000}
        holdingDisplayMode="asset"
        onToggleHoldingDisplayMode={onToggle}
      />,
    )

    const group = screen.getByRole('group', { name: 'BTC market balances' })
    expect(group.textContent).toContain('Available USD')
    expect(group.textContent).toContain('$90,000.00')
    expect(group.querySelector('[title="$500.00 reserved in open orders"]')).toBeTruthy()

    const toggle = screen.getByRole('button', { name: 'BTC balance, switch to USD' })
    expect(toggle.getAttribute('aria-pressed')).toBe('false')
    expect(toggle.textContent).toContain('0.15 BTC')
    expect(toggle.textContent).toContain('⇄ USD')
    expect(toggle.getAttribute('title')).toContain('0.05 BTC reserved in open orders')

    fireEvent.click(toggle)
    expect(onToggle).toHaveBeenCalledTimes(1)
  })

  it('shows live USD value when switched to usd mode', () => {
    render(
      <MarketBalance
        symbol="BTCUSDT"
        portfolio={portfolio}
        latestPrice={62000}
        holdingDisplayMode="usd"
        onToggleHoldingDisplayMode={vi.fn()}
      />,
    )

    const toggle = screen.getByRole('button', { name: 'BTC balance, switch to BTC' })
    expect(toggle.getAttribute('aria-pressed')).toBe('true')
    expect(toggle.textContent).toContain('BTC value')
    expect(toggle.textContent).toContain('$9,300.00')
    expect(toggle.textContent).toContain('⇄ BTC')
  })

  it('handles zero balance, missing portfolio and missing live price gracefully', () => {
    const { rerender } = render(
      <MarketBalance
        symbol="ETHUSDT"
        portfolio={{ cash: 100000, reservedCash: 0, holdings: [] }}
        latestPrice={2000}
        holdingDisplayMode="asset"
        onToggleHoldingDisplayMode={vi.fn()}
      />,
    )

    expect(screen.getByRole('button', { name: 'ETH balance, switch to USD' }).textContent).toContain('0 ETH')

    rerender(
      <MarketBalance
        symbol="ETHUSDT"
        portfolio={{ cash: 100000, reservedCash: 0, holdings: [] }}
        latestPrice={undefined}
        holdingDisplayMode="usd"
        onToggleHoldingDisplayMode={vi.fn()}
      />,
    )
    expect(screen.getByRole('button', { name: 'ETH balance, switch to ETH' }).textContent).toContain('–')

    rerender(
      <MarketBalance
        symbol="ETHUSDT"
        portfolio={null}
        latestPrice={2000}
        holdingDisplayMode="asset"
        onToggleHoldingDisplayMode={vi.fn()}
      />,
    )
    const group = screen.getByRole('group', { name: 'ETH market balances' })
    expect(group.textContent).toContain('Available USD–')
    expect(screen.getByRole('button', { name: 'ETH balance, switch to USD' }).textContent).toContain('–')
  })
})
