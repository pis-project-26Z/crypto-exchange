import { useState, type FormEvent } from 'react'
import { createTrade, TradeError, type TradeSide } from '../api/portfolio'
import { baseAsset, formatPrice } from '../prices/format'
import { tradeErrorMessage } from './messages'

// Only for the estimate before trading; the backend charges its own configured fee
const FEE_RATE = 0.001

type Props = {
  symbol: string
  price: number | undefined
  onTraded: () => void
}

type Mode = 'amount' | 'quantity'

function formatQuantity(quantity: number): string {
  return quantity.toLocaleString('en-US', { maximumFractionDigits: 8 })
}

function estimate(side: TradeSide, mode: Mode, input: number, price: number) {
  const value = mode === 'amount' ? input : input * price
  const quantity = mode === 'amount' ? input / price : input
  const fee = value * FEE_RATE
  return { quantity, fee, total: side === 'BUY' ? value + fee : value - fee }
}

export function TradeForm({ symbol, price, onTraded }: Props) {
  const base = baseAsset(symbol)
  const [side, setSide] = useState<TradeSide>('BUY')
  const [mode, setMode] = useState<Mode>('amount')
  const [value, setValue] = useState('')
  const [message, setMessage] = useState<{ text: string; error: boolean } | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const input = Number(value.replace(',', '.'))
  const preview = price !== undefined && input > 0 ? estimate(side, mode, input, price) : null

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault()
    setSubmitting(true)
    setMessage(null)
    try {
      const trade = await createTrade({ symbol, side, [mode]: input })
      const verb = trade.side === 'BUY' ? 'Bought' : 'Sold'
      setMessage({ text: `${verb} ${formatQuantity(trade.quantity)} ${base} at ${formatPrice(trade.price)}.`, error: false })
      setValue('')
      onTraded()
    } catch (error) {
      const code = error instanceof TradeError ? error.code : 'UNKNOWN'
      setMessage({ text: tradeErrorMessage(code), error: true })
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <form className="ticket-form" onSubmit={onSubmit} aria-label={`${base} order`}>
      <div className="segmented" role="group" aria-label="Side">
        <button type="button" aria-pressed={side === 'BUY'} onClick={() => setSide('BUY')}>
          Buy
        </button>
        <button type="button" aria-pressed={side === 'SELL'} onClick={() => setSide('SELL')}>
          Sell
        </button>
      </div>
      <label className="ticket-input">
        {mode === 'amount' ? (side === 'BUY' ? 'Dollars to spend' : 'Dollars to receive') : `${base} to ${side === 'BUY' ? 'buy' : 'sell'}`}
        <div>
          <input
            aria-label={mode === 'amount' ? 'Amount in USD' : `Quantity of ${base}`}
            inputMode="decimal"
            required
            placeholder={mode === 'amount' ? '500' : '0.01'}
            value={value}
            onChange={(event) => setValue(event.target.value)}
          />
          <span className="segmented" role="group" aria-label="Size in">
            <button type="button" aria-pressed={mode === 'amount'} onClick={() => setMode('amount')}>
              USD
            </button>
            <button type="button" aria-pressed={mode === 'quantity'} onClick={() => setMode('quantity')}>
              {base}
            </button>
          </span>
        </div>
      </label>
      <dl className="estimate" aria-label="Estimate">
        <div>
          <dt>{side === 'BUY' ? 'You get about' : 'You sell about'}</dt>
          <dd>{preview ? `${formatQuantity(Number(preview.quantity.toFixed(8)))} ${base}` : '–'}</dd>
        </div>
        <div>
          <dt>Fee (0.1%)</dt>
          <dd>{preview ? formatPrice(preview.fee) : '–'}</dd>
        </div>
        <div>
          <dt>{side === 'BUY' ? 'You pay about' : 'You receive about'}</dt>
          <dd>{preview ? formatPrice(preview.total) : '–'}</dd>
        </div>
      </dl>
      <button type="submit" className="primary" disabled={submitting}>
        {side === 'BUY' ? `Buy ${base}` : `Sell ${base}`}
      </button>
      {message && (
        <p className={`ticket-message ${message.error ? 'error' : 'up'}`} role={message.error ? 'alert' : 'status'}>
          {message.text}
        </p>
      )}
    </form>
  )
}
