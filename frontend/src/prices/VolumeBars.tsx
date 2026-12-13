import { niceStep } from './chartGeometry'
import { formatVolume } from './format'
import type { ChartCandle } from './history'

const HEADER_HEIGHT = 16

type Props = {
  candles: ChartCandle[]
  unit?: string
  plotLeft: number
  plotWidth: number
  volumeTop: number
  volumeHeight: number
  barWidth: number
  xForCandle: (candle: ChartCandle) => number
  hoveredTime?: number | null
}

export function VolumeBars({
  candles,
  unit,
  plotLeft,
  plotWidth,
  volumeTop,
  volumeHeight,
  barWidth,
  xForCandle,
  hoveredTime = null,
}: Props) {
  const maxVolume = candles.reduce((max, candle) => Math.max(max, candle.volume ?? 0), 0)
  if (maxVolume <= 0 || volumeHeight <= HEADER_HEIGHT) {
    return null
  }

  const step = niceStep(maxVolume, 2)
  const scaleMax = Math.ceil(maxVolume / step) * step
  const scaleMid = scaleMax / 2

  const barsTop = volumeTop + HEADER_HEIGHT
  const barsHeight = volumeHeight - HEADER_HEIGHT
  const bottom = volumeTop + volumeHeight
  const midY = barsTop + barsHeight / 2
  const halfBar = barWidth / 2
  const unitSuffix = unit ? ` ${unit}` : ''

  const hoveredCandle =
    hoveredTime === null ? null : (candles.find((candle) => candle.time === hoveredTime) ?? null)

  return (
    <g className="volume-pane" data-testid="volume-pane">
      <line className="volume-divider" x1={plotLeft} x2={plotLeft + plotWidth} y1={volumeTop} y2={volumeTop} />
      <text className="volume-title" x={plotLeft + 4} y={volumeTop + 11}>
        Volume{unit ? ` (${unit})` : ''}
        {hoveredCandle && hoveredCandle.volume !== null && (
          <tspan className="volume-hover-value">
            {' · '}
            {formatVolume(hoveredCandle.volume)}
            {unitSuffix}
          </tspan>
        )}
      </text>

      <line className="gridline" x1={plotLeft} x2={plotLeft + plotWidth} y1={barsTop} y2={barsTop} />
      <text className="axis" x={plotLeft + plotWidth + 8} y={barsTop} dominantBaseline="middle">
        {formatVolume(scaleMax)}
        {unitSuffix}
      </text>

      <line className="gridline" x1={plotLeft} x2={plotLeft + plotWidth} y1={midY} y2={midY} />
      <text className="axis" x={plotLeft + plotWidth + 8} y={midY} dominantBaseline="middle">
        {formatVolume(scaleMid)}
      </text>

      <line className="volume-divider" x1={plotLeft} x2={plotLeft + plotWidth} y1={bottom} y2={bottom} />
      <text className="axis" x={plotLeft + plotWidth + 8} y={bottom} dominantBaseline="middle">
        0
      </text>

      {candles.map((candle) => {
        if (candle.volume === null || candle.volume <= 0) {
          return null
        }
        const cx = xForCandle(candle)
        if (cx + halfBar < plotLeft || cx - halfBar > plotLeft + plotWidth) {
          return null
        }
        const barHeight = Math.max(1, (candle.volume / scaleMax) * barsHeight)
        const direction = candle.close >= candle.open ? 'up' : 'down'
        const active = hoveredTime !== null && candle.time === hoveredTime ? ' active' : ''
        return (
          <rect
            key={candle.time}
            className={`volume-bar ${direction}${active}`}
            x={Math.max(plotLeft, cx - halfBar)}
            y={bottom - barHeight}
            width={barWidth}
            height={barHeight}
          />
        )
      })}
    </g>
  )
}
