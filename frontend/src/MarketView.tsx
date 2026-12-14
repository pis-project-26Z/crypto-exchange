import { useState } from 'react'
import type { AlertStatus, PriceAlert } from './api/alerts'
import type { ConditionalOrder, OrderStatus } from './api/orders'
import type { Portfolio, Trade } from './api/portfolio'
import type { HistoryRange } from './api/prices'
import { OrdersAndAlertsPanel } from './orders/OrdersAndAlertsPanel'
import { Change } from './portfolio/Change'
import { TradeForm } from './portfolio/TradeForm'
import { valuePortfolio } from './portfolio/valuation'
import { CandlestickChart } from './prices/CandlestickChart'
import { baseAsset, displayName, formatPrice, formatShortDateTime, formatTime, formatVolume } from './prices/format'
import { chartCandles, chartPoints, RANGES, rangeStats } from './prices/history'
import { LineChart, type PriceLevel } from './prices/LineChart'
import { TickerNumber } from './prices/TickerNumber'
import { useHistory } from './prices/useHistory'
import type { PricePoint } from './prices/usePriceStream'

type Props = {
  symbol: string
  livePoints: PricePoint[]
  portfolio: Portfolio | null
  trades?: Trade[]
  orders?: ConditionalOrder[]
  openOrders?: ConditionalOrder[]
  alerts?: PriceAlert[]
  activeAlerts?: PriceAlert[]
  orderStatusFilter?: OrderStatus
  onOrderStatusFilterChange?: (status: OrderStatus | undefined) => void
  alertStatusFilter?: AlertStatus
  onAlertStatusFilterChange?: (status: AlertStatus | undefined) => void
  hasMoreOrders?: boolean
  loadingMoreOrders?: boolean
  onLoadMoreOrders?: () => void
  hasMoreAlerts?: boolean
  loadingMoreAlerts?: boolean
  onLoadMoreAlerts?: () => void
  browserNotifications?: boolean
  onToggleBrowserNotifications?: () => void
  onTraded: () => void
}

type ChartType = 'line' | 'candles'

const RANGE_WORDS: Record<HistoryRange, string> = {
  HOUR: 'in the last hour',
  DAY: 'in the last 24 hours',
  WEEK: 'in the last 7 days',
}

function orderPriceLevels(order: ConditionalOrder, latestPrice: number | undefined): PriceLevel[] {
  if (order.type === 'LIMIT_BUY' && order.targetPrice !== null) {
    return [{ id: `order-${order.id}`, label: `Limit Buy ${formatPrice(order.targetPrice)}`, price: order.targetPrice, tone: 'buy' }]
  }
  if (order.type === 'LIMIT_SELL' && order.targetPrice !== null) {
    return [{ id: `order-${order.id}`, label: `Limit Sell ${formatPrice(order.targetPrice)}`, price: order.targetPrice, tone: 'sell' }]
  }
  if (order.type === 'OCO') {
    const levels: PriceLevel[] = []
    if (order.targetPrice !== null) {
      levels.push({ id: `order-${order.id}-tp`, label: `TP ${formatPrice(order.targetPrice)}`, price: order.targetPrice, tone: 'buy' })
    }
    if (order.stopPrice !== null) {
      levels.push({ id: `order-${order.id}-sl`, label: `SL ${formatPrice(order.stopPrice)}`, price: order.stopPrice, tone: 'sell' })
    }
    return levels
  }
  if (order.type === 'TRAILING_STOP' && order.trailPercent !== null && order.stopPrice !== null) {
    // Reflect live peak ratcheting immediately between reloads
    const effectivePeak =
      latestPrice !== undefined && order.peakPrice !== null ? Math.max(order.peakPrice, latestPrice) : order.peakPrice
    const liveStop =
      effectivePeak !== null ? effectivePeak * (1 - order.trailPercent / 100) : order.stopPrice
    return [{ id: `order-${order.id}`, label: `Trail -${order.trailPercent}% · ${formatPrice(liveStop)}`, price: liveStop, tone: 'sell' }]
  }
  return []
}

export function MarketView({
  symbol,
  livePoints,
  portfolio,
  trades = [],
  orders = [],
  openOrders,
  alerts = [],
  activeAlerts,
  orderStatusFilter,
  onOrderStatusFilterChange,
  alertStatusFilter,
  onAlertStatusFilterChange,
  hasMoreOrders,
  loadingMoreOrders,
  onLoadMoreOrders,
  hasMoreAlerts,
  loadingMoreAlerts,
  onLoadMoreAlerts,
  browserNotifications = false,
  onToggleBrowserNotifications = () => undefined,
  onTraded,
}: Props) {
  const [range, setRange] = useState<HistoryRange>('HOUR')
  const [chartType, setChartType] = useState<ChartType>('line')
  const candles = useHistory(symbol, range)
  const points = chartPoints(candles, livePoints, range)
  const plottedCandles = chartCandles(candles, livePoints, range)
  const stats = rangeStats(candles, livePoints, range)
  const base = baseAsset(symbol)
  const name = displayName(symbol).replace(` (${base})`, '')
  const latest = livePoints.at(-1)?.price
  const first = candles[0]?.open
  const rangeChange = latest !== undefined && first !== undefined ? latest - first : undefined
  const position =
    portfolio &&
    valuePortfolio(portfolio, latest === undefined ? {} : { [symbol]: latest }).holdings.find(
      (row) => row.holding.symbol === symbol,
    )
  const availableQuantity = position
    ? Math.max(0, position.holding.quantity - (position.holding.reservedQuantity ?? 0))
    : 0
  const averageBuyPrice = position?.holding.averagePrice
  const formatX = range === 'HOUR' ? formatTime : formatShortDateTime

  const overlayOrders = openOrders ?? orders.filter((order) => order.status === 'OPEN')
  const overlayAlerts = activeAlerts ?? alerts.filter((alert) => alert.status === 'ACTIVE')

  const priceLevels: PriceLevel[] = [
    ...overlayOrders.flatMap((order) => orderPriceLevels(order, latest)),
    ...overlayAlerts.map((alert): PriceLevel => ({
        id: `alert-${alert.id}`,
        label: `Alert ${alert.condition === 'ABOVE' ? '≥' : '≤'} ${formatPrice(alert.targetPrice)}`,
        price: alert.targetPrice,
        tone: 'alert',
      })),
  ]

  return (
    <div className="market">
      <div className="market-main">
        <section aria-label={displayName(symbol)}>
          <div className="market-head">
            <div>
              <h2 className="market-name">
                {name} <span>{base} / USD</span>
              </h2>
              <strong className="hero-price">{latest === undefined ? '–' : <TickerNumber text={formatPrice(latest)} />}</strong>
              {rangeChange !== undefined && first !== undefined && (
                <p className="range-change">
                  <Change value={rangeChange} percent={(rangeChange / first) * 100} />{' '}
                  <span className="muted">{RANGE_WORDS[range]}</span>
                </p>
              )}
              {stats && (
                <dl className="market-stats" aria-label="Range statistics">
                  <div>
                    <dt>High</dt>
                    <dd>{formatPrice(stats.high)}</dd>
                  </div>
                  <div>
                    <dt>Low</dt>
                    <dd>{formatPrice(stats.low)}</dd>
                  </div>
                  {stats.volume > 0 && (
                    <div>
                      <dt>Volume</dt>
                      <dd>
                        {formatVolume(stats.volume)} {base}
                      </dd>
                    </div>
                  )}
                </dl>
              )}
            </div>
            <div className="chart-controls">
              <div className="segmented" role="group" aria-label="Chart type">
                <button type="button" aria-pressed={chartType === 'line'} onClick={() => setChartType('line')}>
                  Line
                </button>
                <button type="button" aria-pressed={chartType === 'candles'} onClick={() => setChartType('candles')}>
                  Candles
                </button>
              </div>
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
            </div>
          </div>
          {chartType === 'candles' ? (
            <CandlestickChart
              candles={plottedCandles}
              label={displayName(symbol)}
              unit={base}
              formatX={formatX}
              averageBuyPrice={averageBuyPrice}
              trades={trades}
              priceLevels={priceLevels}
            />
          ) : (
            <LineChart
              points={points}
              candles={plottedCandles}
              label={displayName(symbol)}
              unit={base}
              formatX={formatX}
              averageBuyPrice={averageBuyPrice}
              trades={trades}
              priceLevels={priceLevels}
            />
          )}
        </section>
        <OrdersAndAlertsPanel
          symbol={symbol}
          orders={orders}
          alerts={alerts}
          openOrderCount={overlayOrders.length}
          activeAlertCount={overlayAlerts.length}
          orderStatusFilter={orderStatusFilter}
          onOrderStatusFilterChange={onOrderStatusFilterChange}
          alertStatusFilter={alertStatusFilter}
          onAlertStatusFilterChange={onAlertStatusFilterChange}
          hasMoreOrders={hasMoreOrders}
          loadingMoreOrders={loadingMoreOrders}
          onLoadMoreOrders={onLoadMoreOrders}
          hasMoreAlerts={hasMoreAlerts}
          loadingMoreAlerts={loadingMoreAlerts}
          onLoadMoreAlerts={onLoadMoreAlerts}
          browserNotifications={browserNotifications}
          onToggleBrowserNotifications={onToggleBrowserNotifications}
          onChanged={onTraded}
        />
      </div>
      <aside className="ticket" aria-label="Order ticket">
        <h2>Trade {base}</h2>
        <TradeForm
          symbol={symbol}
          price={latest}
          availableCash={portfolio?.cash}
          availableQuantity={availableQuantity}
          averageBuyPrice={averageBuyPrice}
          onTraded={onTraded}
        />
        {portfolio && (
          <div className="position">
            {position ? (
              <>
                <span>
                  You hold {position.holding.quantity} {base}
                  {position.value !== undefined && <> worth {formatPrice(position.value)}</>}
                </span>
                {(position.holding.reservedQuantity ?? 0) > 0 && (
                  <span className="muted">
                    Reserved in orders: {position.holding.reservedQuantity} {base}
                  </span>
                )}
                {position.profit !== undefined && (
                  <span>
                    <Change value={position.profit} percent={position.profitPercent} />{' '}
                    <span className="muted">since you bought</span>
                  </span>
                )}
              </>
            ) : (
              <span className="muted">You do not hold any {base} yet.</span>
            )}
            <span className="muted">Cash available: {formatPrice(portfolio.cash)}</span>
            {(portfolio.reservedCash ?? 0) > 0 && (
              <span className="muted">Cash reserved: {formatPrice(portfolio.reservedCash ?? 0)}</span>
            )}
          </div>
        )}
      </aside>
    </div>
  )
}
