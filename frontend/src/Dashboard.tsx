import { useCallback, useState } from 'react'
import type { User } from './api/auth'
import { MarketView } from './MarketView'
import { ToastStack } from './notifications/ToastStack'
import { useNotifications } from './notifications/useNotifications'
import { useOrdersAndAlerts } from './orders/useOrdersAndAlerts'
import { MarketBalance, type HoldingDisplayMode } from './portfolio/MarketBalance'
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

const HOLDING_DISPLAY_STORAGE_KEY = 'cryptoexchange.holdingDisplayMode'

function readHoldingDisplayMode(): HoldingDisplayMode {
  try {
    return window.localStorage.getItem(HOLDING_DISPLAY_STORAGE_KEY) === 'usd' ? 'usd' : 'asset'
  } catch {
    return 'asset'
  }
}

export function Dashboard({ user, onLogout }: Props) {
  const { series, connected } = usePriceStream()
  const [route, navigate] = useHashRoute()
  const symbols = Object.keys(series).sort((a, b) => a.localeCompare(b))
  const latestPrices = Object.fromEntries(
    symbols.flatMap((symbol) => {
      const latest = series[symbol].at(-1)
      return latest ? [[symbol, latest.price]] : []
    }),
  )
  // Only symbols the backend streams can be selected, whatever the address says
  const selectedSymbol = route.page === 'market' ? (symbols.find((symbol) => symbol === route.symbol) ?? symbols[0] ?? null) : null

  const {
    portfolio,
    trades,
    tradeSideFilter,
    setTradeSideFilter,
    hasMoreTrades,
    loadingMoreTrades,
    loadMoreTrades,
    reload: reloadPortfolio,
  } = usePortfolio()
  const {
    orders,
    openOrders,
    orderStatusFilter,
    setOrderStatusFilter,
    hasMoreOrders,
    loadingMoreOrders,
    loadMoreOrders,
    alerts,
    activeAlerts,
    alertStatusFilter,
    setAlertStatusFilter,
    hasMoreAlerts,
    loadingMoreAlerts,
    loadMoreAlerts,
    marketTrades,
    reload: reloadOrdersAndAlerts,
  } = useOrdersAndAlerts(selectedSymbol)
  const [browserNotifications, setBrowserNotifications] = useState(
    () => typeof Notification !== 'undefined' && Notification.permission === 'granted',
  )
  const [holdingDisplayMode, setHoldingDisplayMode] = useState<HoldingDisplayMode>(readHoldingDisplayMode)
  const [route, navigate] = useHashRoute()

  const toggleHoldingDisplayMode = useCallback(() => {
    setHoldingDisplayMode((current) => {
      const next: HoldingDisplayMode = current === 'asset' ? 'usd' : 'asset'
      try {
        window.localStorage.setItem(HOLDING_DISPLAY_STORAGE_KEY, next)
      } catch {
        // Ignore storage restrictions (e.g. private mode)
      }
      return next
    })
  }, [])

  const reloadAll = useCallback(() => {
    reloadPortfolio()
    reloadOrdersAndAlerts()
  }, [reloadPortfolio, reloadOrdersAndAlerts])

  const { toasts, dismiss } = useNotifications({
    onOrderFilled: reloadAll,
    onPriceAlert: reloadOrdersAndAlerts,
    browserNotifications,
  })

  const toggleBrowserNotifications = useCallback(() => {
    if (browserNotifications) {
      setBrowserNotifications(false)
      return
    }
    if (typeof Notification === 'undefined') {
      return
    }
    if (Notification.permission === 'granted') {
      setBrowserNotifications(true)
    } else if (Notification.permission !== 'denied') {
      void Notification.requestPermission().then((permission) => {
        if (permission === 'granted') {
          setBrowserNotifications(true)
        }
      })
    }
  }, [browserNotifications])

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
          {route.page === 'market' && selectedSymbol && (
            <MarketBalance
              symbol={selectedSymbol}
              portfolio={portfolio}
              latestPrice={latestPrices[selectedSymbol]}
              holdingDisplayMode={holdingDisplayMode}
              onToggleHoldingDisplayMode={toggleHoldingDisplayMode}
            />
          )}
          <button
            type="button"
            className="account"
            aria-label={`Portfolio of ${user.email}`}
            aria-current={route.page === 'portfolio' ? 'page' : undefined}
            onClick={() => navigate({ page: 'portfolio' })}
          >
            <span>{user.email}</span>
            <strong>
              {route.page === 'market' && selectedSymbol
                ? 'Portfolio'
                : portfolio
                  ? formatPrice(valuePortfolio(portfolio, latestPrices).totalValue)
                  : '–'}
            </strong>
          </button>
          <button type="button" className="quiet header-logout" onClick={onLogout}>
            Log out
          </button>
        </div>
      </header>
      {route.page === 'portfolio' ? (
        <PortfolioView
          portfolio={portfolio}
          trades={trades}
          tradeSideFilter={tradeSideFilter}
          onTradeSideFilterChange={setTradeSideFilter}
          hasMoreTrades={hasMoreTrades}
          loadingMoreTrades={loadingMoreTrades}
          onLoadMoreTrades={loadMoreTrades}
          prices={latestPrices}
          onLogout={onLogout}
        />
      ) : selectedSymbol && series[selectedSymbol] ? (
        <MarketView
          key={selectedSymbol}
          symbol={selectedSymbol}
          livePoints={series[selectedSymbol]}
          portfolio={portfolio}
          trades={marketTrades}
          orders={orders}
          openOrders={openOrders}
          alerts={alerts}
          activeAlerts={activeAlerts}
          orderStatusFilter={orderStatusFilter}
          onOrderStatusFilterChange={setOrderStatusFilter}
          alertStatusFilter={alertStatusFilter}
          onAlertStatusFilterChange={setAlertStatusFilter}
          hasMoreOrders={hasMoreOrders}
          loadingMoreOrders={loadingMoreOrders}
          onLoadMoreOrders={loadMoreOrders}
          hasMoreAlerts={hasMoreAlerts}
          loadingMoreAlerts={loadingMoreAlerts}
          onLoadMoreAlerts={loadMoreAlerts}
          browserNotifications={browserNotifications}
          onToggleBrowserNotifications={toggleBrowserNotifications}
          onTraded={reloadAll}
        />
      ) : (
        <p className="empty">Waiting for the first prices…</p>
      )}
      <ToastStack toasts={toasts} onDismiss={dismiss} />
    </div>
  )
}
