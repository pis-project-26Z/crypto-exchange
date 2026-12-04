import { useState } from 'react'
import type { HistoryRange } from './api/prices'
import type { Portfolio } from './api/portfolio'
import { Change } from './portfolio/Change'
import { TradeForm } from './portfolio/TradeForm'
import { valuePortfolio } from './portfolio/valuation'
import { baseAsset, formatPrice, formatShortDateTime, formatTime } from './prices/format'
import { chartPoints, RANGES } from './prices/history'
import { PriceCard } from './prices/PriceCard'
import { useHistory } from './prices/useHistory'
import type { PricePoint } from './prices/usePriceStream'

type Props = {
  symbol: string
  livePoints: PricePoint[]
  portfolio: Portfolio | null
  onTraded: () => void
}

export function MarketView({ symbol, livePoints, portfolio, onTraded }: Props) {
  const [range, setRange] = useState<HistoryRange>('HOUR')
  const candles = useHistory(symbol, range)
  const points = chartPoints(candles, livePoints, range)
  const latest = livePoints.at(-1)?.price
  const position =
    portfolio &&
    valuePortfolio(portfolio, latest === undefined ? {} : { [symbol]: latest }).holdings.find(
      (row) => row.holding.symbol === symbol,
    )

  const rangeSelector = (
    <div className="segmented" role="group" aria-label="Chart range">
      {RANGES.map((option) => (
        <button
          key={option.range}
          type="button"
          aria-pressed={range === option.range}
          onClick={() => setRange(option.range)}
        >
          {option.label}
        </button>
      ))}
    </div>
  )

  return (
    <PriceCard
      symbol={symbol}
      points={points}
      price={latest}
      controls={rangeSelector}
      formatX={range === 'HOUR' ? formatTime : formatShortDateTime}
    >
      <TradeForm symbol={symbol} onTraded={onTraded} />
      <p className="position muted">
        {position ? (
          <>
            You hold {position.holding.quantity} {baseAsset(symbol)}
            {position.value !== undefined && <> worth {formatPrice(position.value)}</>}
            {position.profit !== undefined && (
              <>
                {' · '}
                <Change value={position.profit} percent={position.profitPercent} />
              </>
            )}
          </>
        ) : (
          <>You do not hold any {baseAsset(symbol)}.</>
        )}
        {portfolio && <> Cash available: {formatPrice(portfolio.cash)}.</>}
      </p>
    </PriceCard>
  )
}
