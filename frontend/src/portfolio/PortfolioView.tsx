import type { Portfolio, Trade, TradeSide } from '../api/portfolio'
import { baseAsset, formatPercent, formatPrice } from '../prices/format'
import { TickerNumber } from '../prices/TickerNumber'
import { Change } from './Change'
import { PortfolioSummary } from './PortfolioSummary'
import { TradeHistory } from './TradeHistory'
import { valuePortfolio } from './valuation'

type Props = {
  portfolio: Portfolio | null
  trades: Trade[]
  tradeSideFilter?: TradeSide
  onTradeSideFilterChange?: (side: TradeSide | undefined) => void
  hasMoreTrades?: boolean
  loadingMoreTrades?: boolean
  onLoadMoreTrades?: () => void
  prices: Record<string, number>
  onLogout: () => void
}

// Categorical colors follow the currency, not its size, so a currency keeps its color as amounts change
const SERIES_COLORS: Record<string, string> = {
  BTCUSDT: 'var(--series-1)',
  ETHUSDT: 'var(--series-2)',
  SOLUSDT: 'var(--series-3)',
}

export function PortfolioView({
  portfolio,
  trades,
  tradeSideFilter,
  onTradeSideFilterChange,
  hasMoreTrades,
  loadingMoreTrades,
  onLoadMoreTrades,
  prices,
  onLogout,
}: Props) {
  if (!portfolio) {
    return <p className="empty">Loading your portfolio…</p>
  }
  const valuation = valuePortfolio(portfolio, prices)
  const totalCash = portfolio.cash + (portfolio.reservedCash ?? 0)
  const parts = [
    { key: 'cash', label: 'Cash', value: totalCash, color: 'var(--cash)' },
    ...valuation.holdings.map((row) => ({
      key: row.holding.symbol,
      label: baseAsset(row.holding.symbol),
      value: row.value ?? row.cost,
      color: SERIES_COLORS[row.holding.symbol] ?? 'var(--ink-soft)',
    })),
  ]

  return (
    <div className="portfolio">
      <section className="portfolio-hero" aria-label="Portfolio value">
        <p>Total value</p>
        <strong className="hero-price">
          <TickerNumber text={formatPrice(valuation.totalValue)} />
        </strong>
        <p>
          <Change value={valuation.unrealizedProfit} /> unrealized on your holdings
        </p>
      </section>
      <section className="allocation" aria-label="Allocation">
        <div className="allocation-bar" aria-hidden="true">
          {parts.map((part) => (
            <span key={part.key} style={{ flexGrow: part.value, background: part.color }} />
          ))}
        </div>
        <ul className="allocation-legend">
          {parts.map((part) => (
            <li key={part.key}>
              <span className="swatch" style={{ background: part.color }} />
              <strong>{part.label}</strong>
              <span>{formatPrice(part.value)}</span>
              <span className="muted">{formatPercent((part.value / valuation.totalValue) * 100)}</span>
            </li>
          ))}
        </ul>
      </section>
      <PortfolioSummary portfolio={portfolio} prices={prices} />
      <TradeHistory
        trades={trades}
        sideFilter={tradeSideFilter}
        onSideFilterChange={onTradeSideFilterChange}
        hasMore={hasMoreTrades}
        loadingMore={loadingMoreTrades}
        onLoadMore={onLoadMoreTrades}
      />
      <button type="button" className="quiet portfolio-logout" onClick={onLogout}>
        Log out
      </button>
    </div>
  )
}
