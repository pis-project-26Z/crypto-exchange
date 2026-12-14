import type { Portfolio } from '../api/portfolio'
import { baseAsset, formatPrice, formatQuantity } from '../prices/format'
import { TickerNumber } from '../prices/TickerNumber'

export type HoldingDisplayMode = 'asset' | 'usd'

type Props = {
  symbol: string
  portfolio: Portfolio | null
  latestPrice: number | undefined
  holdingDisplayMode: HoldingDisplayMode
  onToggleHoldingDisplayMode: () => void
}

export function MarketBalance({
  symbol,
  portfolio,
  latestPrice,
  holdingDisplayMode,
  onToggleHoldingDisplayMode,
}: Props) {
  const base = baseAsset(symbol)
  const holding = portfolio?.holdings.find((item) => item.symbol === symbol)
  const quantity = holding?.quantity ?? 0
  const reservedQuantity = holding?.reservedQuantity ?? 0
  const reservedCash = portfolio?.reservedCash ?? 0
  const usdValue = latestPrice !== undefined ? quantity * latestPrice : undefined
  const isUsd = holdingDisplayMode === 'usd'

  const cashTitle =
    reservedCash > 0 ? `${formatPrice(reservedCash)} reserved in open orders` : 'Available USD cash balance'
  const holdingTitle =
    reservedQuantity > 0
      ? `${formatQuantity(reservedQuantity)} ${base} reserved in open orders · Click to show in ${isUsd ? base : 'USD'}`
      : `Click to view ${base} balance in ${isUsd ? base : 'USD'}`

  return (
    <div className="market-balance" role="group" aria-label={`${base} market balances`}>
      <div className="balance-pill" title={cashTitle}>
        <span className="balance-label">Available USD</span>
        <strong>{portfolio ? formatPrice(portfolio.cash) : '–'}</strong>
      </div>
      <button
        type="button"
        className="balance-pill balance-toggle"
        aria-pressed={isUsd}
        aria-label={`${base} balance, switch to ${isUsd ? base : 'USD'}`}
        title={holdingTitle}
        onClick={onToggleHoldingDisplayMode}
      >
        <span className="balance-label">
          <span>{isUsd ? `${base} value` : `${base} balance`}</span>
          <span className="balance-switch-hint" aria-hidden="true">
            ⇄ {isUsd ? base : 'USD'}
          </span>
        </span>
        <strong>
          {!portfolio ? (
            '–'
          ) : isUsd ? (
            usdValue === undefined ? (
              '–'
            ) : (
              <TickerNumber text={formatPrice(usdValue)} />
            )
          ) : (
            `${formatQuantity(quantity)} ${base}`
          )}
        </strong>
      </button>
    </div>
  )
}
