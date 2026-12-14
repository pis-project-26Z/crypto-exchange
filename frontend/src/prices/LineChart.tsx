import { useLayoutEffect, useRef, useState, type PointerEvent } from 'react'
import { formatPrice, formatTime } from './format'
import type { PricePoint } from './usePriceStream'

const MARGIN = { top: 12, right: 92, bottom: 26, left: 0 }
const Y_TICKS = 4

export type PriceLevel = {
  id: string
  label: string
  price: number
  tone: 'buy' | 'sell' | 'alert'
}

type Props = {
  points: PricePoint[]
  label: string
  formatX?: (time: number) => string
  priceLevels?: PriceLevel[]
}

function niceStep(range: number, count: number): number {
  const rough = range / count
  const magnitude = 10 ** Math.floor(Math.log10(rough))
  const normalized = rough / magnitude
  const nice = normalized < 1.5 ? 1 : normalized < 3 ? 2 : normalized < 7 ? 5 : 10
  return nice * magnitude
}

function nearestIndex(points: PricePoint[], time: number): number {
  let low = 0
  let high = points.length - 1
  while (low < high) {
    const middle = Math.floor((low + high) / 2)
    if (points[middle].time < time) {
      low = middle + 1
    } else {
      high = middle
    }
  }
  if (low > 0 && time - points[low - 1].time < points[low].time - time) {
    return low - 1
  }
  return low
}

export function LineChart({ points, label, formatX = formatTime, priceLevels = [] }: Props) {
  const containerRef = useRef<HTMLDivElement>(null)
  const [size, setSize] = useState({ width: 600, height: 300 })
  const { width, height } = size
  // The hovered time, not the point index, so the tooltip stays on its point while new points arrive
  const [hoveredTime, setHoveredTime] = useState<number | null>(null)

  useLayoutEffect(() => {
    const container = containerRef.current
    if (!container || typeof ResizeObserver === 'undefined') {
      return
    }
    const observer = new ResizeObserver(([entry]) =>
      setSize({ width: entry.contentRect.width, height: Math.max(entry.contentRect.height, 200) }),
    )
    observer.observe(container)
    return () => observer.disconnect()
  }, [])

  if (points.length < 2) {
    return (
      <div className="empty" ref={containerRef}>
        Waiting for prices…
      </div>
    )
  }

  const plotWidth = Math.max(width - MARGIN.left - MARGIN.right, 1)
  const plotHeight = height - MARGIN.top - MARGIN.bottom
  const firstTime = points[0].time
  const lastTime = points[points.length - 1].time
  const prices = points.map((point) => point.price)
  const low = Math.min(...prices)
  const high = Math.max(...prices)
  // A flat line still gets some vertical room instead of a zero-height scale
  const padding = high > low ? (high - low) * 0.1 : Math.max(high * 0.0005, 0.01)
  const step = niceStep(high - low + 2 * padding, Y_TICKS)
  const yMin = Math.floor((low - padding) / step) * step
  const yMax = Math.ceil((high + padding) / step) * step

  const x = (time: number) => MARGIN.left + ((time - firstTime) / Math.max(lastTime - firstTime, 1)) * plotWidth
  const y = (price: number) => MARGIN.top + (1 - (price - yMin) / (yMax - yMin)) * plotHeight

  const line = points.map((point, index) => `${index === 0 ? 'M' : 'L'}${x(point.time).toFixed(1)},${y(point.price).toFixed(1)}`).join('')
  const yTicks: number[] = []
  for (let tick = yMin; tick <= yMax + step / 2; tick += step) {
    yTicks.push(tick)
  }
  const xTicks = [firstTime, (firstTime + lastTime) / 2, lastTime]

  const onPointerMove = (event: PointerEvent<SVGRectElement>) => {
    const bounds = event.currentTarget.getBoundingClientRect()
    const time = firstTime + ((event.clientX - bounds.left) / Math.max(bounds.width, 1)) * (lastTime - firstTime)
    setHoveredTime(time)
  }

  const hoveredPoint = hoveredTime === null ? null : points[nearestIndex(points, hoveredTime)]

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
        <path className="area" d={`${line}L${x(lastTime).toFixed(1)},${MARGIN.top + plotHeight}L${x(firstTime).toFixed(1)},${MARGIN.top + plotHeight}Z`} />
        <path className="line" d={line} />
        {priceLevels
          .filter((level) => level.price >= yMin && level.price <= yMax)
          .map((level) => {
            const levelY = y(level.price)
            const labelY = levelY - MARGIN.top >= 16 ? levelY - 4 : levelY + 12
            return (
              <g key={level.id} className={`price-level ${level.tone}`} data-testid="price-level-line">
                <line x1={MARGIN.left} x2={MARGIN.left + plotWidth} y1={levelY} y2={levelY} />
                <text x={MARGIN.left + 4} y={labelY}>
                  {level.label}
                </text>
              </g>
            )
          })}
        {hoveredPoint && (
          <g>
            <line
              className="crosshair"
              x1={x(hoveredPoint.time)}
              x2={x(hoveredPoint.time)}
              y1={MARGIN.top}
              y2={MARGIN.top + plotHeight}
            />
            <circle className="marker" cx={x(hoveredPoint.time)} cy={y(hoveredPoint.price)} r={5} />
          </g>
        )}
        <rect
          x={MARGIN.left}
          y={MARGIN.top}
          width={plotWidth}
          height={plotHeight}
          fill="transparent"
          onPointerMove={onPointerMove}
          onPointerLeave={() => setHoveredTime(null)}
          data-testid="chart-hit-area"
        />
      </svg>
      {hoveredPoint && (
        <div
          className="tooltip"
          style={{
            left: Math.min(Math.max(x(hoveredPoint.time) - 60, 0), Math.max(width - 140, 0)),
          }}
        >
          <span className="muted">{formatX(hoveredPoint.time)}</span>
          <strong>{formatPrice(hoveredPoint.price)}</strong>
        </div>
      )}
    </div>
  )
}
