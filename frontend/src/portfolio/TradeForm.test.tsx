import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createTrade, TradeError } from '../api/portfolio'
import { TradeForm } from './TradeForm'

vi.mock('../api/portfolio', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../api/portfolio')>()),
  createTrade: vi.fn(),
}))

afterEach(() => vi.mocked(createTrade).mockReset())

describe('TradeForm', () => {
  it('buys for a dollar amount by default and reports the result', async () => {
    vi.mocked(createTrade).mockResolvedValue({
      id: 1, symbol: 'BTCUSDT', side: 'BUY', quantity: 0.00833, price: 60000, value: 499.8, fee: 0.5,
      realizedProfit: null, executedAt: '2026-12-04T12:00:00Z',
    })
    const onTraded = vi.fn()
    render(<TradeForm symbol="BTCUSDT" onTraded={onTraded} />)

    fireEvent.change(screen.getByLabelText('Amount in USD'), { target: { value: '500' } })
    fireEvent.submit(screen.getByRole('form', { name: 'BTC order' }))

    await waitFor(() => expect(onTraded).toHaveBeenCalled())
    expect(createTrade).toHaveBeenCalledWith({ symbol: 'BTCUSDT', side: 'BUY', amount: 500 })
    expect(screen.getByRole('status').textContent).toContain('Bought 0.00833 BTC at $60,000.00')
  })

  it('sells a quantity of the currency', async () => {
    vi.mocked(createTrade).mockResolvedValue({
      id: 2, symbol: 'BTCUSDT', side: 'SELL', quantity: 0.01, price: 60000, value: 600, fee: 0.6,
      realizedProfit: 5, executedAt: '2026-12-04T12:00:00Z',
    })
    render(<TradeForm symbol="BTCUSDT" onTraded={vi.fn()} />)

    fireEvent.click(screen.getByRole('button', { name: 'Sell' }))
    fireEvent.click(screen.getByRole('button', { name: 'BTC' }))
    fireEvent.change(screen.getByLabelText('Quantity of BTC'), { target: { value: '0,01' } })
    fireEvent.submit(screen.getByRole('form', { name: 'BTC order' }))

    await waitFor(() => expect(createTrade).toHaveBeenCalledWith({ symbol: 'BTCUSDT', side: 'SELL', quantity: 0.01 }))
  })

  it('shows a readable error when the trade is rejected', async () => {
    vi.mocked(createTrade).mockRejectedValue(new TradeError('INSUFFICIENT_FUNDS', 'Not enough cash'))
    const onTraded = vi.fn()
    render(<TradeForm symbol="BTCUSDT" onTraded={onTraded} />)

    fireEvent.change(screen.getByLabelText('Amount in USD'), { target: { value: '1000000' } })
    fireEvent.submit(screen.getByRole('form', { name: 'BTC order' }))

    expect((await screen.findByRole('alert')).textContent).toBe('Not enough cash for this trade.')
    expect(onTraded).not.toHaveBeenCalled()
  })
})
