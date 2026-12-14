import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createOrder } from '../api/orders'
import { createTrade, TradeError } from '../api/portfolio'
import { TradeForm } from './TradeForm'

vi.mock('../api/portfolio', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../api/portfolio')>()),
  createTrade: vi.fn(),
}))

vi.mock('../api/orders', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../api/orders')>()),
  createOrder: vi.fn(),
}))

afterEach(() => {
  vi.mocked(createTrade).mockReset()
  vi.mocked(createOrder).mockReset()
})

describe('TradeForm', () => {
  it('buys for a dollar amount by default and reports the result', async () => {
    vi.mocked(createTrade).mockResolvedValue({
      id: 1, symbol: 'BTCUSDT', side: 'BUY', quantity: 0.00833, price: 60000, value: 499.8, fee: 0.5,
      realizedProfit: null, executedAt: '2026-12-04T12:00:00Z',
    })
    const onTraded = vi.fn()
    render(<TradeForm symbol="BTCUSDT" price={60000} onTraded={onTraded} />)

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
    render(<TradeForm symbol="BTCUSDT" price={60000} onTraded={vi.fn()} />)

    fireEvent.click(screen.getByRole('button', { name: 'Sell' }))
    fireEvent.click(screen.getByRole('button', { name: 'BTC' }))
    fireEvent.change(screen.getByLabelText('Quantity of BTC'), { target: { value: '0,01' } })
    fireEvent.submit(screen.getByRole('form', { name: 'BTC order' }))

    await waitFor(() => expect(createTrade).toHaveBeenCalledWith({ symbol: 'BTCUSDT', side: 'SELL', quantity: 0.01 }))
  })

  it('shows a readable error when the trade is rejected', async () => {
    vi.mocked(createTrade).mockRejectedValue(new TradeError('INSUFFICIENT_FUNDS', 'Not enough cash'))
    const onTraded = vi.fn()
    render(<TradeForm symbol="BTCUSDT" price={60000} onTraded={onTraded} />)

    fireEvent.change(screen.getByLabelText('Amount in USD'), { target: { value: '1000000' } })
    fireEvent.submit(screen.getByRole('form', { name: 'BTC order' }))

    expect((await screen.findByRole('alert')).textContent).toBe('Not enough cash for this trade.')
    expect(onTraded).not.toHaveBeenCalled()
  })

  it('previews the quantity, fee and total before buying', () => {
    render(<TradeForm symbol="BTCUSDT" price={60000} onTraded={vi.fn()} />)

    fireEvent.change(screen.getByLabelText('Amount in USD'), { target: { value: '600' } })

    const values = screen.getAllByRole('definition').map((value) => value.textContent)
    expect(values).toEqual(['0.01 BTC', '$0.60', '$600.60'])
  })

  it('previews what a sale of a quantity brings in', () => {
    render(<TradeForm symbol="BTCUSDT" price={60000} onTraded={vi.fn()} />)

    fireEvent.click(screen.getByRole('button', { name: 'Sell' }))
    fireEvent.click(screen.getByRole('button', { name: 'BTC' }))
    fireEvent.change(screen.getByLabelText('Quantity of BTC'), { target: { value: '0.1' } })

    expect(screen.getByText('You receive about').nextElementSibling?.textContent).toBe('$5,994.00')
  })

  it('places a Limit Buy order with a limit price', async () => {
    vi.mocked(createOrder).mockResolvedValue({
      id: 12,
      symbol: 'BTCUSDT',
      type: 'LIMIT_BUY',
      targetPrice: 58000,
      stopPrice: null,
      trailPercent: null,
      peakPrice: null,
      quantity: 0.1,
      reservedCash: 5805.8,
      reservedQuantity: 0,
      status: 'OPEN',
      filledTrigger: null,
      filledPrice: null,
      tradeId: null,
      createdAt: '2026-12-04T12:00:00Z',
      filledAt: null,
    })
    const onTraded = vi.fn()
    render(<TradeForm symbol="BTCUSDT" price={60000} onTraded={onTraded} />)

    fireEvent.click(screen.getByRole('button', { name: 'Limit' }))
    fireEvent.change(screen.getByLabelText('Limit price in USD'), { target: { value: '58000' } })
    fireEvent.click(screen.getByRole('button', { name: 'BTC' }))
    fireEvent.change(screen.getByLabelText('Quantity of BTC'), { target: { value: '0.1' } })
    fireEvent.submit(screen.getByRole('form', { name: 'BTC order' }))

    await waitFor(() => expect(onTraded).toHaveBeenCalled())
    expect(createOrder).toHaveBeenCalledWith({
      symbol: 'BTCUSDT',
      type: 'LIMIT_BUY',
      targetPrice: 58000,
      quantity: 0.1,
    })
    expect(screen.getByRole('status').textContent).toContain('Limit Buy placed for 0.1 BTC at $58,000.00')
  })

  it('places an OCO order pairing Take-Profit and Stop-Loss with PnL preview', async () => {
    vi.mocked(createOrder).mockResolvedValue({
      id: 13,
      symbol: 'BTCUSDT',
      type: 'OCO',
      targetPrice: 65000,
      stopPrice: 55000,
      trailPercent: null,
      peakPrice: null,
      quantity: 0.1,
      reservedCash: 0,
      reservedQuantity: 0.1,
      status: 'OPEN',
      filledTrigger: null,
      filledPrice: null,
      tradeId: null,
      createdAt: '2026-12-04T12:00:00Z',
      filledAt: null,
    })
    render(
      <TradeForm
        symbol="BTCUSDT"
        price={60000}
        availableQuantity={0.1}
        averageBuyPrice={60000}
        onTraded={vi.fn()}
      />,
    )

    fireEvent.click(screen.getByRole('button', { name: 'OCO' }))
    fireEvent.change(screen.getByLabelText('Take-Profit price in USD'), { target: { value: '65000' } })
    fireEvent.change(screen.getByLabelText('Stop-Loss price in USD'), { target: { value: '55000' } })
    fireEvent.click(screen.getByRole('button', { name: 'Max' }))

    expect(screen.getByText('At Take-Profit')).toBeTruthy()
    expect(screen.getByText('At Stop-Loss')).toBeTruthy()

    fireEvent.submit(screen.getByRole('form', { name: 'BTC order' }))

    await waitFor(() =>
      expect(createOrder).toHaveBeenCalledWith({
        symbol: 'BTCUSDT',
        type: 'OCO',
        targetPrice: 65000,
        stopPrice: 55000,
        quantity: 0.1,
      }),
    )
  })

  it('places a Trailing Stop order using a callback percentage preset', async () => {
    vi.mocked(createOrder).mockResolvedValue({
      id: 14,
      symbol: 'BTCUSDT',
      type: 'TRAILING_STOP',
      targetPrice: null,
      stopPrice: 57000,
      trailPercent: 5,
      peakPrice: 60000,
      quantity: 0.1,
      reservedCash: 0,
      reservedQuantity: 0.1,
      status: 'OPEN',
      filledTrigger: null,
      filledPrice: null,
      tradeId: null,
      createdAt: '2026-12-04T12:00:00Z',
      filledAt: null,
    })
    render(<TradeForm symbol="BTCUSDT" price={60000} availableQuantity={0.1} onTraded={vi.fn()} />)

    fireEvent.click(screen.getByRole('button', { name: 'Trailing' }))
    fireEvent.click(screen.getByRole('button', { name: '5%' }))
    fireEvent.click(screen.getByRole('button', { name: 'Max' }))
    expect(screen.getByText('$57,000.00')).toBeTruthy()

    fireEvent.submit(screen.getByRole('form', { name: 'BTC order' }))

    await waitFor(() =>
      expect(createOrder).toHaveBeenCalledWith({
        symbol: 'BTCUSDT',
        type: 'TRAILING_STOP',
        trailPercent: 5,
        quantity: 0.1,
      }),
    )
  })

  it('attaches an OCO order right after a Market Buy when TP/SL checkbox is enabled', async () => {
    vi.mocked(createTrade).mockResolvedValue({
      id: 20, symbol: 'BTCUSDT', side: 'BUY', quantity: 0.05, price: 60000, value: 3000, fee: 3,
      realizedProfit: null, executedAt: '2026-12-04T12:00:00Z',
    })
    vi.mocked(createOrder).mockResolvedValue({
      id: 21, symbol: 'BTCUSDT', type: 'OCO', targetPrice: 66000, stopPrice: 54000,
      trailPercent: null, peakPrice: null, quantity: 0.05, reservedCash: 0, reservedQuantity: 0.05,
      status: 'OPEN', filledTrigger: null, filledPrice: null, tradeId: null,
      createdAt: '2026-12-04T12:00:00Z', filledAt: null,
    })
    render(<TradeForm symbol="BTCUSDT" price={60000} onTraded={vi.fn()} />)

    fireEvent.change(screen.getByLabelText('Amount in USD'), { target: { value: '3000' } })
    fireEvent.click(screen.getByLabelText(/Attach Take-Profit/))
    fireEvent.change(screen.getByLabelText('Take-Profit price in USD'), { target: { value: '66000' } })
    fireEvent.change(screen.getByLabelText('Stop-Loss price in USD'), { target: { value: '54000' } })
    fireEvent.submit(screen.getByRole('form', { name: 'BTC order' }))

    await waitFor(() =>
      expect(createOrder).toHaveBeenCalledWith({
        symbol: 'BTCUSDT',
        type: 'OCO',
        targetPrice: 66000,
        stopPrice: 54000,
        quantity: 0.05,
      }),
    )
  })

  it('rejects OCO when Stop-Loss is not below Take-Profit and fills presets on buy and sell', async () => {
    render(
      <TradeForm
        symbol="BTCUSDT"
        price={60000}
        availableCash={10010}
        availableQuantity={0.4}
        onTraded={vi.fn()}
      />,
    )

    fireEvent.click(screen.getByRole('button', { name: '50%' }))
    expect((screen.getByLabelText('Amount in USD') as HTMLInputElement).value).toBe('5000')

    fireEvent.click(screen.getByRole('button', { name: 'BTC' }))
    fireEvent.click(screen.getByRole('button', { name: 'Max' }))
    expect(Number((screen.getByLabelText('Quantity of BTC') as HTMLInputElement).value)).toBeGreaterThan(0.16)

    fireEvent.click(screen.getByRole('button', { name: 'Sell' }))
    fireEvent.click(screen.getByRole('button', { name: 'USD' }))
    fireEvent.click(screen.getByRole('button', { name: '25%' }))
    expect((screen.getByLabelText('Amount in USD') as HTMLInputElement).value).toBe('6000')

    fireEvent.click(screen.getByRole('button', { name: 'OCO' }))
    fireEvent.change(screen.getByLabelText('Take-Profit price in USD'), { target: { value: '50000' } })
    fireEvent.change(screen.getByLabelText('Stop-Loss price in USD'), { target: { value: '55000' } })
    fireEvent.change(screen.getByLabelText('Quantity of BTC'), { target: { value: '0.1' } })
    fireEvent.submit(screen.getByRole('form', { name: 'BTC order' }))

    expect(screen.getByRole('alert').textContent).toContain('Take-Profit price must be higher than Stop-Loss price')
    expect(createOrder).not.toHaveBeenCalled()
  })
})
