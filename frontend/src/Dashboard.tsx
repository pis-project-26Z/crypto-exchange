import type { User } from './api/auth'
import { MarketView } from './MarketView'
import { PortfolioView } from './portfolio/PortfolioView'
import { usePortfolio } from './portfolio/usePortfolio'
import { valuePortfolio } from './portfolio/valuation'
import { baseAsset, formatPrice } from './prices/format'
import { usePriceStream } from './prices/usePriceStream'
import { useHashRoute } from './useHashRoute'
import { AppVersion } from './version/AppVersion'

type Props = {
  user: User
  onLogout: () => void
}

export function Dashboard({ user, onLogout }: Props) {
  const { series, connected } = usePriceStream()
  const { portfolio, trades, reload } = usePortfolio()
  const [route, navigate] = useHashRoute()
  const symbols = Object.keys(series).sort((a, b) => a.localeCompare(b))
  const latestPrices = Object.fromEntries(
    symbols.flatMap((symbol) => {
      const latest = series[symbol].at(-1)
      return latest ? [[symbol, latest.price]] : []
    }),
  )
  // Only symbols the backend streams can be selected, whatever the address says
  const selectedSymbol = route.page === 'market' ? (symbols.find((symbol) => symbol === route.symbol) ?? symbols[0]) : null

  return (
    <div className="page">
      <header className="topbar">
        <div className="brand">
          Crypto Exchange
          <AppVersion />
          <span
            className={`status ${connected ? 'live' : ''}`}
            role="img"
            aria-label={connected ? 'Live prices' : 'Connecting to prices…'}
            title={connected ? 'Live prices' : 'Connecting to prices…'}
          />
        </div>
        <nav className="tabs" aria-label="Markets">
          {symbols.map((symbol) => (
            <button
              key={symbol}
              type="button"
              className="tab"
              aria-label={baseAsset(symbol)}
              aria-current={symbol === selectedSymbol ? 'page' : undefined}
              onClick={() => navigate({ page: 'market', symbol })}
            >
              <strong>{baseAsset(symbol)}</strong>
              <span>{latestPrices[symbol] === undefined ? '–' : formatPrice(latestPrices[symbol])}</span>
            </button>
          ))}
        </nav>
        <div className="account-area">
          <button
            type="button"
            className="account"
            aria-label={`Portfolio of ${user.email}`}
            aria-current={route.page === 'portfolio' ? 'page' : undefined}
            onClick={() => navigate({ page: 'portfolio' })}
          >
            <span>{user.email}</span>
            <strong>{portfolio ? formatPrice(valuePortfolio(portfolio, latestPrices).totalValue) : '–'}</strong>
          </button>
          <button type="button" className="quiet header-logout" onClick={onLogout}>
            Log out
          </button>
        </div>
      </header>
      {route.page === 'portfolio' ? (
        <PortfolioView portfolio={portfolio} trades={trades} prices={latestPrices} onLogout={onLogout} />
      ) : selectedSymbol && series[selectedSymbol] ? (
        <MarketView
          key={selectedSymbol}
          symbol={selectedSymbol}
          livePoints={series[selectedSymbol]}
          portfolio={portfolio}
          trades={trades.filter((trade) => trade.symbol === selectedSymbol)}
          onTraded={reload}
        />
      ) : (
        <p className="empty">Waiting for the first prices…</p>
      )}
    </div>
  )
}
