import type { User } from './api/auth'
import { MarketView } from './MarketView'
import { PortfolioSummary } from './portfolio/PortfolioSummary'
import { TradeHistory } from './portfolio/TradeHistory'
import { usePortfolio } from './portfolio/usePortfolio'
import { valuePortfolio } from './portfolio/valuation'
import { baseAsset, formatPrice } from './prices/format'
import { usePriceStream } from './prices/usePriceStream'
import { useHashRoute } from './useHashRoute'

type Props = {
  user: User
  onLogout: () => void
}

export function Dashboard({ user, onLogout }: Props) {
  const { series, connected } = usePriceStream()
  const { portfolio, trades, reload } = usePortfolio()
  const [route, navigate] = useHashRoute()
  const symbols = Object.keys(series).sort()
  const latestPrices = Object.fromEntries(
    symbols.flatMap((symbol) => {
      const latest = series[symbol].at(-1)
      return latest ? [[symbol, latest.price]] : []
    }),
  )
  const selectedSymbol = route.page === 'market' ? (route.symbol ?? symbols[0]) : null

  return (
    <div className="page">
      <header className="topbar">
        <div className="brand">
          <h1>Crypto Exchange</h1>
          <span className="muted">{connected ? 'Live prices' : 'Connecting to prices…'}</span>
        </div>
        <nav className="tabs" aria-label="Markets">
          {symbols.map((symbol) => (
            <button
              key={symbol}
              type="button"
              className="tab"
              aria-current={symbol === selectedSymbol ? 'page' : undefined}
              onClick={() => navigate({ page: 'market', symbol })}
            >
              {baseAsset(symbol)}
            </button>
          ))}
        </nav>
        <div className="account-area">
          <button
            type="button"
            className="account"
            aria-current={route.page === 'portfolio' ? 'page' : undefined}
            onClick={() => navigate({ page: 'portfolio' })}
          >
            <span>{user.email}</span>
            <strong>{portfolio ? formatPrice(valuePortfolio(portfolio, latestPrices).totalValue) : '–'}</strong>
          </button>
          <button type="button" onClick={onLogout}>
            Log out
          </button>
        </div>
      </header>
      {route.page === 'portfolio' ? (
        <div className="stack">
          {portfolio && <PortfolioSummary portfolio={portfolio} prices={latestPrices} />}
          <TradeHistory trades={trades} />
        </div>
      ) : selectedSymbol && series[selectedSymbol] ? (
        <MarketView
          key={selectedSymbol}
          symbol={selectedSymbol}
          livePoints={series[selectedSymbol]}
          portfolio={portfolio}
          onTraded={reload}
        />
      ) : (
        <p className="muted">Waiting for the first prices…</p>
      )}
    </div>
  )
}
