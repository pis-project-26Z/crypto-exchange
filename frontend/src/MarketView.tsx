import type { Portfolio } from './api/portfolio'
import { Change } from './portfolio/Change'
import { TradeForm } from './portfolio/TradeForm'
import { valuePortfolio } from './portfolio/valuation'
import { baseAsset, formatPrice } from './prices/format'
import { PriceCard } from './prices/PriceCard'
import type { PricePoint } from './prices/usePriceStream'

type Props = {
  symbol: string
  points: PricePoint[]
  portfolio: Portfolio | null
  onTraded: () => void
}

export function MarketView({ symbol, points, portfolio, onTraded }: Props) {
  const latest = points.at(-1)
  const position =
    portfolio && valuePortfolio(portfolio, latest ? { [symbol]: latest.price } : {}).holdings.find(
      (row) => row.holding.symbol === symbol,
    )

  return (
    <PriceCard symbol={symbol} points={points}>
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
