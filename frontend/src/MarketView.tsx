import { useState } from 'react'
import type { HistoryRange } from './api/prices'
import type { Portfolio, Trade } from './api/portfolio'
import { Change } from './portfolio/Change'
import { TradeForm } from './portfolio/TradeForm'
import { valuePortfolio } from './portfolio/valuation'
import { CandlestickChart } from './prices/CandlestickChart'
import { baseAsset, displayName, formatPrice, formatShortDateTime, formatTime, formatVolume } from './prices/format'
import { chartCandles, chartPoints, RANGES, rangeStats } from './prices/history'
import { LineChart } from './prices/LineChart'
import { TickerNumber } from './prices/TickerNumber'
import { useHistory } from './prices/useHistory'
import type { PricePoint } from './prices/usePriceStream'

type Props = {
  symbol: string
  livePoints: PricePoint[]
  portfolio: Portfolio | null
  trades?: Trade[]
  onTraded: () => void
}

type ChartType = 'line' | 'candles'

const RANGE_WORDS: Record<HistoryRange, string> = {
  HOUR: 'in the last hour',
  DAY: 'in the last 24 hours',
  WEEK: 'in the last 7 days',
}

export function MarketView({ symbol, livePoints, portfolio, trades = [], onTraded }: Props) {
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
  const averageBuyPrice = position?.holding.averagePrice
  const formatX = range === 'HOUR' ? formatTime : formatShortDateTime

  return (
    <div className="market">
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
          />
        )}
      </section>
      <aside className="ticket" aria-label="Order ticket">
        <h2>Trade {base}</h2>
        <TradeForm symbol={symbol} price={latest} onTraded={onTraded} />
        {portfolio && (
          <div className="position">
            {position ? (
              <>
                <span>
                  You hold {position.holding.quantity} {base}
                  {position.value !== undefined && <> worth {formatPrice(position.value)}</>}
                </span>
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
          </div>
        )}
      </aside>
    </div>
  )
}
