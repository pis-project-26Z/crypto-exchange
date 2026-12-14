import { useState, type PointerEvent } from 'react'
import type { Trade } from '../api/portfolio'
import { AvgPriceLine } from './AvgPriceLine'
import { computeYAxis, MARGIN, nearestIndexBy, splitPlotLayout, useChartSize } from './chartGeometry'
import { formatPrice, formatTime, formatVolume } from './format'
import type { ChartCandle } from './history'
import { buildTradeMarkers } from './tradeMarkers'
import { TradeMarkers, TradeMarkerTooltip } from './TradeMarkers'
import { VolumeBars } from './VolumeBars'
import type { PriceLevel } from './LineChart'

type Props = {
  candles: ChartCandle[]
  label: string
  unit: string
  formatX?: (time: number) => string
  averageBuyPrice?: number
  trades?: Trade[]
  priceLevels?: PriceLevel[]
}

export function CandlestickChart({
  candles,
  label,
  unit,
  formatX = formatTime,
  averageBuyPrice,
  trades = [],
  priceLevels = [],
}: Props) {
  const { containerRef, width, height } = useChartSize()
  // Store the candle open time so the hover tooltip stays anchored as new ticks arrive
  const [hoveredTime, setHoveredTime] = useState<number | null>(null)
  const [hoveredMarkerId, setHoveredMarkerId] = useState<string | null>(null)

  if (candles.length < 2) {
    return (
      <div className="empty" ref={containerRef}>
        Waiting for prices…
      </div>
    )
  }

  const hasVolume = candles.some((candle) => candle.volume !== null && candle.volume > 0)
  const { plotWidth, priceTop, priceHeight, volumeTop, volumeHeight, totalPlotHeight } = splitPlotLayout(
    width,
    height,
    hasVolume,
  )

  const firstTime = candles[0].time
  const lastTime = candles[candles.length - 1].closeTime
  const low = Math.min(...candles.map((candle) => candle.low))
  const high = Math.max(...candles.map((candle) => candle.high))
  const { yMin, yMax, ticks: yTicks } = computeYAxis(low, high, averageBuyPrice)

  const timeSpan = Math.max(lastTime - firstTime, 1)
  const xTime = (time: number) => MARGIN.left + ((time - firstTime) / timeSpan) * plotWidth
  const xCandle = (candle: ChartCandle) => xTime((candle.time + candle.closeTime) / 2)
  const y = (price: number) => priceTop + (1 - (price - yMin) / (yMax - yMin)) * priceHeight

  const candleDuration = candles[0].closeTime - candles[0].time
  const bodyWidth = Math.max(2, Math.min(18, (candleDuration / timeSpan) * plotWidth * 0.7))
  const halfBody = bodyWidth / 2
  const xTicks = [firstTime, (firstTime + lastTime) / 2, lastTime]

  const onPointerMove = (event: PointerEvent<SVGRectElement>) => {
    const bounds = event.currentTarget.getBoundingClientRect()
    const time = firstTime + ((event.clientX - bounds.left) / Math.max(bounds.width, 1)) * (lastTime - firstTime)
    const index = nearestIndexBy(candles, time, (candle) => (candle.time + candle.closeTime) / 2)
    setHoveredTime(candles[index].time)
  }

  const hoveredCandle =
    hoveredTime === null ? null : (candles.find((candle) => candle.time === hoveredTime) ?? null)
  const markers = buildTradeMarkers({
    trades,
    firstTime,
    lastTime,
    x: xTime,
    y,
    minY: priceTop + 8,
    maxY: priceTop + priceHeight - 8,
  })
  const hoveredMarker = hoveredMarkerId === null ? null : (markers.find((marker) => marker.id === hoveredMarkerId) ?? null)

  return (
    <div className="chart" ref={containerRef}>
      <svg width={width} height={height} role="img" aria-label={`${label} candlestick chart`}>
        {yTicks.map((tick) => (
          <g key={tick}>
            <line className="gridline" x1={MARGIN.left} x2={MARGIN.left + plotWidth} y1={y(tick)} y2={y(tick)} />
            <text className="axis" x={MARGIN.left + plotWidth + 8} y={y(tick)} dominantBaseline="middle">
              {formatPrice(tick)}
            </text>
          </g>
        ))}
        {xTicks.map((tick, index) => (
          <text
            key={tick}
            className="axis"
            x={xTime(tick)}
            y={height - 6}
            textAnchor={index === 0 ? 'start' : index === xTicks.length - 1 ? 'end' : 'middle'}
          >
            {formatX(tick)}
          </text>
        ))}
        {!hoveredMarker && hoveredCandle && (
          <line
            className="crosshair"
            x1={xCandle(hoveredCandle)}
            x2={xCandle(hoveredCandle)}
            y1={priceTop}
            y2={priceTop + totalPlotHeight}
          />
        )}
        <g className="candles" data-testid="candles-layer">
          {candles.map((candle) => {
            const cx = xCandle(candle)
            const direction = candle.close >= candle.open ? 'up' : 'down'
            const bodyTop = y(Math.max(candle.open, candle.close))
            const bodyBottom = y(Math.min(candle.open, candle.close))
            const bodyHeight = Math.max(1.5, bodyBottom - bodyTop)
            const isHovered = hoveredCandle?.time === candle.time
            return (
              <g key={candle.time} className={`candle ${direction}${isHovered ? ' active' : ''}`}>
                <line className="wick" x1={cx} x2={cx} y1={y(candle.high)} y2={y(candle.low)} />
                <rect className="body" x={cx - halfBody} y={bodyTop} width={bodyWidth} height={bodyHeight} rx={1} />
              </g>
            )
          })}
        </g>
        {priceLevels
          .filter((level) => level.price >= yMin && level.price <= yMax)
          .map((level) => {
            const levelY = y(level.price)
            const labelY = levelY - priceTop >= 16 ? levelY - 4 : levelY + 12
            return (
              <g key={level.id} className={`price-level ${level.tone}`} data-testid="price-level-line">
                <line x1={MARGIN.left} x2={MARGIN.left + plotWidth} y1={levelY} y2={levelY} />
                <text x={MARGIN.left + 4} y={labelY}>
                  {level.label}
                </text>
              </g>
            )
          })}
        {averageBuyPrice !== undefined && (
          <AvgPriceLine
            averageBuyPrice={averageBuyPrice}
            yMin={yMin}
            yMax={yMax}
            plotLeft={MARGIN.left}
            plotWidth={plotWidth}
            priceTop={priceTop}
            priceHeight={priceHeight}
            y={y}
          />
        )}
        {hasVolume && (
          <VolumeBars
            candles={candles}
            unit={unit}
            plotLeft={MARGIN.left}
            plotWidth={plotWidth}
            volumeTop={volumeTop}
            volumeHeight={volumeHeight}
            barWidth={bodyWidth}
            xForCandle={xCandle}
            hoveredTime={hoveredCandle?.time ?? null}
          />
        )}
        <rect
          x={MARGIN.left}
          y={priceTop}
          width={plotWidth}
          height={totalPlotHeight}
          fill="transparent"
          onPointerMove={onPointerMove}
          onPointerLeave={() => setHoveredTime(null)}
          data-testid="chart-hit-area"
        />
        <TradeMarkers
          markers={markers}
          unit={unit}
          hoveredId={hoveredMarker?.id ?? null}
          onHover={(cluster) => setHoveredMarkerId(cluster?.id ?? null)}
        />
      </svg>
      {hoveredMarker ? (
        <TradeMarkerTooltip cluster={hoveredMarker} unit={unit} formatX={formatX} width={width} />
      ) : (
        hoveredCandle && (
          <div
            className="tooltip ohlc-tooltip"
            style={{
              left: Math.min(Math.max(xCandle(hoveredCandle) - 90, 0), Math.max(width - 210, 0)),
            }}
          >
            <span className="muted">{formatX(hoveredCandle.time)}</span>
            <dl className="ohlc-grid">
              <div>
                <dt>O</dt>
                <dd>{formatPrice(hoveredCandle.open)}</dd>
              </div>
              <div>
                <dt>H</dt>
                <dd>{formatPrice(hoveredCandle.high)}</dd>
              </div>
              <div>
                <dt>L</dt>
                <dd>{formatPrice(hoveredCandle.low)}</dd>
              </div>
              <div>
                <dt>C</dt>
                <dd className={hoveredCandle.close >= hoveredCandle.open ? 'up' : 'down'}>
                  {formatPrice(hoveredCandle.close)}
                </dd>
              </div>
              {hoveredCandle.volume !== null && (
                <div className="ohlc-vol">
                  <dt>Vol</dt>
                  <dd>
                    {formatVolume(hoveredCandle.volume)} {unit}
                  </dd>
                </div>
              )}
            </dl>
          </div>
        )
      )}
    </div>
  )
}
