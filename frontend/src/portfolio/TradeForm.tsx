import { useState, type FormEvent } from 'react'
import { createOrder } from '../api/orders'
import { createTrade, TradeError, type TradeSide } from '../api/portfolio'
import { baseAsset, formatPercent, formatPrice } from '../prices/format'
import { tradeErrorMessage } from './messages'

// Only for the estimate before trading; the backend charges its own configured fee
const FEE_RATE = 0.001
const SIZE_PRESETS = [0.25, 0.5, 0.75, 1] as const
const TRAIL_PRESETS = [1, 2, 5, 10] as const

type Props = {
  symbol: string
  price: number | undefined
  availableCash?: number
  availableQuantity?: number
  averageBuyPrice?: number
  onTraded: () => void
}

type Mode = 'amount' | 'quantity'
type TicketKind = 'MARKET' | 'LIMIT' | 'OCO' | 'TRAILING_STOP'

const TICKET_KINDS: { kind: TicketKind; label: string }[] = [
  { kind: 'MARKET', label: 'Market' },
  { kind: 'LIMIT', label: 'Limit' },
  { kind: 'OCO', label: 'OCO' },
  { kind: 'TRAILING_STOP', label: 'Trailing' },
]

function formatQuantity(quantity: number): string {
  return quantity.toLocaleString('en-US', { maximumFractionDigits: 8 })
}

function estimate(side: TradeSide, mode: Mode, input: number, price: number) {
  const value = mode === 'amount' ? input : input * price
  const quantity = mode === 'amount' ? input / price : input
  const fee = value * FEE_RATE
  return { quantity, fee, total: side === 'BUY' ? value + fee : value - fee }
}

function estimatePnl(quantity: number, exitPrice: number, referencePrice: number) {
  const gross = quantity * exitPrice
  const proceeds = gross * (1 - FEE_RATE)
  const cost = quantity * referencePrice
  const pnl = proceeds - cost
  const percent = cost > 0 ? (pnl / cost) * 100 : 0
  return { pnl, percent }
}

function parseNumber(text: string): number {
  return Number(text.replace(',', '.'))
}

export function TradeForm({
  symbol,
  price,
  availableCash,
  availableQuantity,
  averageBuyPrice,
  onTraded,
}: Props) {
  const base = baseAsset(symbol)
  const [kind, setKind] = useState<TicketKind>('MARKET')
  const [side, setSide] = useState<TradeSide>('BUY')
  const [mode, setMode] = useState<Mode>('amount')
  const [value, setValue] = useState('')
  const [limitPriceText, setLimitPriceText] = useState('')
  const [attachTpSl, setAttachTpSl] = useState(false)
  const [tpPriceText, setTpPriceText] = useState('')
  const [slPriceText, setSlPriceText] = useState('')
  const [trailPercentText, setTrailPercentText] = useState('2')
  const [message, setMessage] = useState<{ text: string; error: boolean } | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const effectiveSide: TradeSide = kind === 'OCO' || kind === 'TRAILING_STOP' ? 'SELL' : side
  const input = parseNumber(value)
  const limitPrice = parseNumber(limitPriceText)
  const tpPrice = parseNumber(tpPriceText)
  const slPrice = parseNumber(slPriceText)
  const trailPercent = parseNumber(trailPercentText)

  const executionPrice = kind === 'LIMIT' ? (limitPrice > 0 ? limitPrice : undefined) : price
  const preview = executionPrice !== undefined && input > 0 ? estimate(effectiveSide, mode, input, executionPrice) : null
  const trailingTrigger =
    price !== undefined && trailPercent > 0 && trailPercent < 100 ? price * (1 - trailPercent / 100) : undefined

  const referenceCost = averageBuyPrice ?? price
  const ocoQuantity = preview?.quantity ?? 0
  const showOcoPnl =
    (kind === 'OCO' || (kind === 'MARKET' && effectiveSide === 'BUY' && attachTpSl)) &&
    ocoQuantity > 0 &&
    referenceCost !== undefined
  const tpPnl = showOcoPnl && tpPrice > 0 ? estimatePnl(ocoQuantity, tpPrice, referenceCost) : null
  const slPnl = showOcoPnl && slPrice > 0 ? estimatePnl(ocoQuantity, slPrice, referenceCost) : null

  const onSelectKind = (next: TicketKind) => {
    setKind(next)
    setMessage(null)
    if (next === 'OCO' || next === 'TRAILING_STOP') {
      setSide('SELL')
      setMode('quantity')
    }
    if (next === 'LIMIT' && !limitPriceText && price !== undefined) {
      setLimitPriceText(price.toFixed(2))
    }
    if (next === 'OCO' && price !== undefined) {
      if (!tpPriceText) setTpPriceText((price * 1.05).toFixed(2))
      if (!slPriceText) setSlPriceText((price * 0.95).toFixed(2))
    }
  }

  const onToggleAttachTpSl = (checked: boolean) => {
    setAttachTpSl(checked)
    if (checked && price !== undefined) {
      if (!tpPriceText) setTpPriceText((price * 1.05).toFixed(2))
      if (!slPriceText) setSlPriceText((price * 0.95).toFixed(2))
    }
  }

  const applyPreset = (fraction: number) => {
    if (effectiveSide === 'BUY') {
      if (availableCash === undefined || availableCash <= 0) return
      // Leave room for the 0.1% fee when buying with 100% of cash
      const maxSpendable = availableCash / (1 + FEE_RATE)
      const dollars = Math.floor(maxSpendable * fraction * 100) / 100
      if (mode === 'amount') {
        setValue(dollars > 0 ? String(dollars) : '')
      } else if (executionPrice !== undefined && executionPrice > 0) {
        const qty = Number(((dollars / executionPrice)).toFixed(6))
        setValue(qty > 0 ? String(qty) : '')
      }
    } else {
      if (availableQuantity === undefined || availableQuantity <= 0) return
      const qty = Number((availableQuantity * fraction).toFixed(8))
      if (mode === 'quantity') {
        setValue(qty > 0 ? String(qty) : '')
      } else if (executionPrice !== undefined && executionPrice > 0) {
        const dollars = Math.floor(qty * executionPrice * 100) / 100
        setValue(dollars > 0 ? String(dollars) : '')
      }
    }
  }

  const canUsePresets =
    effectiveSide === 'BUY'
      ? availableCash !== undefined && availableCash > 0
      : availableQuantity !== undefined && availableQuantity > 0

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault()
    setMessage(null)

    if ((kind === 'OCO' || (kind === 'MARKET' && effectiveSide === 'BUY' && attachTpSl)) && !(tpPrice > slPrice && slPrice > 0)) {
      setMessage({ text: 'Take-Profit price must be higher than Stop-Loss price.', error: true })
      return
    }

    setSubmitting(true)
    try {
      if (kind === 'MARKET') {
        const trade = await createTrade({ symbol, side: effectiveSide, [mode]: input })
        const verb = trade.side === 'BUY' ? 'Bought' : 'Sold'
        if (effectiveSide === 'BUY' && attachTpSl) {
          await createOrder({
            symbol,
            type: 'OCO',
            targetPrice: tpPrice,
            stopPrice: slPrice,
            quantity: trade.quantity,
          })
          setMessage({
            text: `${verb} ${formatQuantity(trade.quantity)} ${base} at ${formatPrice(trade.price)} with TP ${formatPrice(tpPrice)} / SL ${formatPrice(slPrice)}.`,
            error: false,
          })
        } else {
          setMessage({
            text: `${verb} ${formatQuantity(trade.quantity)} ${base} at ${formatPrice(trade.price)}.`,
            error: false,
          })
        }
      } else if (kind === 'LIMIT') {
        const type = effectiveSide === 'BUY' ? 'LIMIT_BUY' : 'LIMIT_SELL'
        const order = await createOrder({ symbol, type, targetPrice: limitPrice, [mode]: input })
        setMessage({
          text: `Limit ${effectiveSide === 'BUY' ? 'Buy' : 'Sell'} placed for ${formatQuantity(order.quantity)} ${base} at ${formatPrice(limitPrice)}.`,
          error: false,
        })
      } else if (kind === 'OCO') {
        const order = await createOrder({
          symbol,
          type: 'OCO',
          targetPrice: tpPrice,
          stopPrice: slPrice,
          [mode]: input,
        })
        setMessage({
          text: `OCO placed for ${formatQuantity(order.quantity)} ${base} (TP ${formatPrice(tpPrice)} / SL ${formatPrice(slPrice)}).`,
          error: false,
        })
      } else {
        const order = await createOrder({
          symbol,
          type: 'TRAILING_STOP',
          trailPercent,
          [mode]: input,
        })
        setMessage({
          text: `Trailing Stop (${trailPercent}%) placed for ${formatQuantity(order.quantity)} ${base} — initial stop ${formatPrice(order.stopPrice ?? 0)}.`,
          error: false,
        })
      }
      setValue('')
      onTraded()
    } catch (error) {
      const code = error instanceof TradeError ? error.code : 'UNKNOWN'
      setMessage({ text: tradeErrorMessage(code), error: true })
    } finally {
      setSubmitting(false)
    }
  }

  const submitLabel =
    kind === 'MARKET'
      ? effectiveSide === 'BUY'
        ? attachTpSl
          ? `Buy ${base} + TP/SL`
          : `Buy ${base}`
        : `Sell ${base}`
      : kind === 'LIMIT'
        ? effectiveSide === 'BUY'
          ? 'Place Limit Buy'
          : 'Place Limit Sell'
        : kind === 'OCO'
          ? 'Place OCO (TP / SL)'
          : 'Place Trailing Stop'

  return (
    <form className="ticket-form" onSubmit={onSubmit} aria-label={`${base} order`}>
      <div className="segmented ticket-kinds" role="group" aria-label="Order type">
        {TICKET_KINDS.map((option) => (
          <button
            key={option.kind}
            type="button"
            aria-pressed={kind === option.kind}
            onClick={() => onSelectKind(option.kind)}
          >
            {option.label}
          </button>
        ))}
      </div>

      {(kind === 'MARKET' || kind === 'LIMIT') && (
        <div className="segmented" role="group" aria-label="Side">
          <button type="button" aria-pressed={side === 'BUY'} onClick={() => setSide('BUY')}>
            Buy
          </button>
          <button type="button" aria-pressed={side === 'SELL'} onClick={() => setSide('SELL')}>
            Sell
          </button>
        </div>
      )}

      {kind === 'LIMIT' && (
        <label className="ticket-input">
          {effectiveSide === 'BUY' ? 'Limit price (buy at or below)' : 'Limit price (sell at or above)'}
          <input
            aria-label="Limit price in USD"
            inputMode="decimal"
            required
            placeholder={price !== undefined ? price.toFixed(2) : '60000'}
            value={limitPriceText}
            onChange={(event) => setLimitPriceText(event.target.value)}
          />
        </label>
      )}

      {kind === 'OCO' && (
        <div className="oco-fields">
          <p className="muted ticket-hint">
            One-Cancels-the-Other: reserves {base} once and sells when either Take-Profit or Stop-Loss is hit.
          </p>
          <label className="ticket-input">
            Take-Profit price (sell if rises to ≥)
            <input
              aria-label="Take-Profit price in USD"
              inputMode="decimal"
              required
              placeholder={price !== undefined ? (price * 1.05).toFixed(2) : '65000'}
              value={tpPriceText}
              onChange={(event) => setTpPriceText(event.target.value)}
            />
          </label>
          <label className="ticket-input">
            Stop-Loss price (sell if drops to ≤)
            <input
              aria-label="Stop-Loss price in USD"
              inputMode="decimal"
              required
              placeholder={price !== undefined ? (price * 0.95).toFixed(2) : '55000'}
              value={slPriceText}
              onChange={(event) => setSlPriceText(event.target.value)}
            />
          </label>
        </div>
      )}

      {kind === 'TRAILING_STOP' && (
        <div className="trailing-fields">
          <p className="muted ticket-hint">
            Stop price automatically follows new highs upward and sells on a pullback of this percentage.
          </p>
          <label className="ticket-input">
            Callback distance (%)
            <input
              aria-label="Trailing callback percent"
              inputMode="decimal"
              required
              placeholder="2"
              value={trailPercentText}
              onChange={(event) => setTrailPercentText(event.target.value)}
            />
          </label>
          <div className="preset-row" role="group" aria-label="Callback presets">
            {TRAIL_PRESETS.map((pct) => (
              <button key={pct} type="button" onClick={() => setTrailPercentText(String(pct))}>
                {pct}%
              </button>
            ))}
          </div>
          {trailingTrigger !== undefined && (
            <p className="muted ticket-hint">
              Initial trigger: <strong>{formatPrice(trailingTrigger)}</strong>
            </p>
          )}
        </div>
      )}

      <label className="ticket-input">
        {mode === 'amount'
          ? effectiveSide === 'BUY'
            ? 'Dollars to spend'
            : 'Dollars to receive'
          : `${base} to ${effectiveSide === 'BUY' ? 'buy' : 'sell'}`}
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

      {canUsePresets && (
        <div className="preset-row" role="group" aria-label="Size presets">
          {SIZE_PRESETS.map((fraction) => (
            <button key={fraction} type="button" onClick={() => applyPreset(fraction)}>
              {fraction === 1 ? 'Max' : `${fraction * 100}%`}
            </button>
          ))}
        </div>
      )}

      {kind === 'MARKET' && effectiveSide === 'BUY' && (
        <div className="tp-sl-box">
          <label className="tp-sl-toggle">
            <input
              type="checkbox"
              checked={attachTpSl}
              onChange={(event) => onToggleAttachTpSl(event.target.checked)}
            />
            <span>Attach Take-Profit &amp; Stop-Loss (OCO)</span>
          </label>
          {attachTpSl && (
            <div className="oco-fields">
              <label className="ticket-input">
                Take-Profit price (USD)
                <input
                  aria-label="Take-Profit price in USD"
                  inputMode="decimal"
                  required
                  placeholder={price !== undefined ? (price * 1.05).toFixed(2) : '65000'}
                  value={tpPriceText}
                  onChange={(event) => setTpPriceText(event.target.value)}
                />
              </label>
              <label className="ticket-input">
                Stop-Loss price (USD)
                <input
                  aria-label="Stop-Loss price in USD"
                  inputMode="decimal"
                  required
                  placeholder={price !== undefined ? (price * 0.95).toFixed(2) : '55000'}
                  value={slPriceText}
                  onChange={(event) => setSlPriceText(event.target.value)}
                />
              </label>
            </div>
          )}
        </div>
      )}

      <dl className="estimate" aria-label="Estimate">
        <div>
          <dt>{effectiveSide === 'BUY' ? 'You get about' : 'You sell about'}</dt>
          <dd>{preview ? `${formatQuantity(Number(preview.quantity.toFixed(8)))} ${base}` : '–'}</dd>
        </div>
        <div>
          <dt>Fee (0.1%)</dt>
          <dd>{preview ? formatPrice(preview.fee) : '–'}</dd>
        </div>
        <div>
          <dt>
            {kind === 'LIMIT' && effectiveSide === 'BUY'
              ? 'Reserved cash'
              : effectiveSide === 'BUY'
                ? 'You pay about'
                : 'You receive about'}
          </dt>
          <dd>{preview ? formatPrice(preview.total) : '–'}</dd>
        </div>
        {tpPnl && (
          <div>
            <dt>At Take-Profit</dt>
            <dd className={tpPnl.pnl >= 0 ? 'up' : 'down'}>
              {tpPnl.pnl >= 0 ? '+' : ''}
              {formatPrice(tpPnl.pnl)} ({tpPnl.percent >= 0 ? '+' : ''}
              {formatPercent(tpPnl.percent)})
            </dd>
          </div>
        )}
        {slPnl && (
          <div>
            <dt>At Stop-Loss</dt>
            <dd className={slPnl.pnl >= 0 ? 'up' : 'down'}>
              {slPnl.pnl >= 0 ? '+' : ''}
              {formatPrice(slPnl.pnl)} ({slPnl.percent >= 0 ? '+' : ''}
              {formatPercent(slPnl.percent)})
            </dd>
          </div>
        )}
      </dl>

      <button type="submit" className="primary" disabled={submitting}>
        {submitLabel}
      </button>
      {message && (
        <p className={`ticket-message ${message.error ? 'error' : 'up'}`} role={message.error ? 'alert' : 'status'}>
          {message.text}
        </p>
      )}
    </form>
  )
}
