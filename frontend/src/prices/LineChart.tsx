import { useState, type PointerEvent } from 'react'
import type { Trade } from '../api/portfolio'
import { AvgPriceLine } from './AvgPriceLine'
import { computeYAxis, MARGIN, nearestIndexBy, splitPlotLayout, useChartSize } from './chartGeometry'
import { formatPrice, formatTime, formatVolume } from './format'
import type { ChartCandle } from './history'
import { buildTradeMarkers } from './tradeMarkers'
import { TradeMarkers, TradeMarkerTooltip } from './TradeMarkers'
import type { PricePoint } from './usePriceStream'
import { VolumeBars } from './VolumeBars'

export type PriceLevel = {
  id: string
  label: string
  price: number
  tone: 'buy' | 'sell' | 'alert'
}

type Props = {
  points: PricePoint[]
  label: string
  unit?: string
  formatX?: (time: number) => string
  candles?: ChartCandle[]
  averageBuyPrice?: number
  trades?: Trade[]
  priceLevels?: PriceLevel[]
}

export function LineChart({
  points,
  label,
  unit,
  formatX = formatTime,
  candles = [],
  averageBuyPrice,
  trades = [],
  priceLevels = [],
}: Props) {
  const { containerRef, width, height } = useChartSize()
  // The hovered time, not the point index, so the tooltip stays on its point while new points arrive
  const [hoveredTime, setHoveredTime] = useState<number | null>(null)
  const [hoveredMarkerId, setHoveredMarkerId] = useState<string | null>(null)

  if (points.length < 2) {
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

  const firstTime = points[0].time
  const lastTime = points[points.length - 1].time
  const prices = points.map((point) => point.price)
  const low = Math.min(...prices)
  const high = Math.max(...prices)
  const { yMin, yMax, ticks: yTicks } = computeYAxis(low, high, averageBuyPrice)

  const timeSpan = Math.max(lastTime - firstTime, 1)
  const x = (time: number) => MARGIN.left + ((time - firstTime) / timeSpan) * plotWidth
  const y = (price: number) => priceTop + (1 - (price - yMin) / (yMax - yMin)) * priceHeight

  const line = points.map((point, index) => `${index === 0 ? 'M' : 'L'}${x(point.time).toFixed(1)},${y(point.price).toFixed(1)}`).join('')
  const xTicks = [firstTime, (firstTime + lastTime) / 2, lastTime]

  const onPointerMove = (event: PointerEvent<SVGRectElement>) => {
    const bounds = event.currentTarget.getBoundingClientRect()
    const time = firstTime + ((event.clientX - bounds.left) / Math.max(bounds.width, 1)) * (lastTime - firstTime)
    setHoveredTime(time)
  }

  const hoveredPoint = hoveredTime === null ? null : points[nearestIndexBy(points, hoveredTime, (point) => point.time)]
  const hoveredCandle =
    hoveredPoint === null || !hasVolume
      ? null
      : (candles.find((candle) => hoveredPoint.time >= candle.time && hoveredPoint.time <= candle.closeTime) ?? null)
  const markers = buildTradeMarkers({
    trades,
    firstTime,
    lastTime,
    x,
    y,
    minY: priceTop + 8,
    maxY: priceTop + priceHeight - 8,
  })
  const hoveredMarker = hoveredMarkerId === null ? null : (markers.find((marker) => marker.id === hoveredMarkerId) ?? null)
  const candleDuration = candles.length > 0 ? candles[0].closeTime - candles[0].time : 60_000
  const volumeBarWidth = Math.max(2, Math.min(14, (candleDuration / timeSpan) * plotWidth * 0.7))

  return (
    <div className="chart" ref={containerRef}>
      <svg width={width} height={height} role="img" aria-label={`${label} price chart`}>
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
            x={x(tick)}
            y={height - 6}
            textAnchor={index === 0 ? 'start' : index === xTicks.length - 1 ? 'end' : 'middle'}
          >
            {formatX(tick)}
          </text>
        ))}
        <path
          className="area"
          d={`${line}L${x(lastTime).toFixed(1)},${priceTop + priceHeight}L${x(firstTime).toFixed(1)},${priceTop + priceHeight}Z`}
        />
        <path className="line" d={line} />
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
            barWidth={volumeBarWidth}
            xForCandle={(candle) => x((candle.time + candle.closeTime) / 2)}
            hoveredTime={hoveredCandle?.time ?? null}
          />
        )}
        {!hoveredMarker && hoveredPoint && (
          <g>
            <line
              className="crosshair"
              x1={x(hoveredPoint.time)}
              x2={x(hoveredPoint.time)}
              y1={priceTop}
              y2={priceTop + totalPlotHeight}
            />
            <circle className="marker" cx={x(hoveredPoint.time)} cy={y(hoveredPoint.price)} r={5} />
          </g>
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
        hoveredPoint && (
          <div
            className="tooltip"
            style={{
              left: Math.min(Math.max(x(hoveredPoint.time) - 60, 0), Math.max(width - 140, 0)),
            }}
          >
            <span className="muted">{formatX(hoveredPoint.time)}</span>
            <strong>{formatPrice(hoveredPoint.price)}</strong>
            {hoveredCandle && hoveredCandle.volume !== null && (
              <span className="muted">
                Vol {formatVolume(hoveredCandle.volume)}
                {unit ? ` ${unit}` : ''}
              </span>
            )}
          </div>
        )
      )}
    </div>
  )
}
