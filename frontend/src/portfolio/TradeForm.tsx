import { useState, type FormEvent } from 'react'
import { createTrade, TradeError, type TradeSide } from '../api/portfolio'
import { baseAsset, formatPrice } from '../prices/format'
import { tradeErrorMessage } from './messages'

type Props = {
  symbol: string
  onTraded: () => void
}

type Mode = 'amount' | 'quantity'

export function TradeForm({ symbol, onTraded }: Props) {
  const base = baseAsset(symbol)
  const [side, setSide] = useState<TradeSide>('BUY')
  const [mode, setMode] = useState<Mode>('amount')
  const [value, setValue] = useState('')
  const [message, setMessage] = useState<{ text: string; error: boolean } | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault()
    const number = Number(value.replace(',', '.'))
    setSubmitting(true)
    setMessage(null)
    try {
      const trade = await createTrade({ symbol, side, [mode]: number })
      const verb = trade.side === 'BUY' ? 'Bought' : 'Sold'
      setMessage({ text: `${verb} ${trade.quantity} ${base} at ${formatPrice(trade.price)}.`, error: false })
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
    <form className="trade-form" onSubmit={onSubmit} aria-label={`${base} order`}>
      <div className="segmented" role="group" aria-label="Side">
        <button type="button" aria-pressed={side === 'BUY'} onClick={() => setSide('BUY')}>
          Buy
        </button>
        <button type="button" aria-pressed={side === 'SELL'} onClick={() => setSide('SELL')}>
          Sell
        </button>
      </div>
      <div className="segmented" role="group" aria-label="Size in">
        <button type="button" aria-pressed={mode === 'amount'} onClick={() => setMode('amount')}>
          USD
        </button>
        <button type="button" aria-pressed={mode === 'quantity'} onClick={() => setMode('quantity')}>
          {base}
        </button>
      </div>
      <input
        aria-label={mode === 'amount' ? 'Amount in USD' : `Quantity of ${base}`}
        inputMode="decimal"
        required
        placeholder={mode === 'amount' ? 'e.g. 500' : 'e.g. 0.01'}
        value={value}
        onChange={(event) => setValue(event.target.value)}
      />
      <button type="submit" className="primary" disabled={submitting}>
        {side === 'BUY' ? `Buy ${base}` : `Sell ${base}`}
      </button>
      {message && (
        <p className={message.error ? 'error' : 'muted'} role={message.error ? 'alert' : 'status'}>
          {message.text}
        </p>
      )}
    </form>
  )
}
