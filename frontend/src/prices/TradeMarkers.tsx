import { Change } from '../portfolio/Change'
import { formatPrice, formatQuantity } from './format'
import type { TradeMarkerCluster } from './tradeMarkers'

const MAX_TOOLTIP_TRADES = 5

type MarkersProps = {
  markers: TradeMarkerCluster[]
  unit?: string
  hoveredId: string | null
  onHover: (cluster: TradeMarkerCluster | null) => void
}

function markerPoints(side: TradeMarkerCluster['side'], cx: number, cy: number): string {
  if (side === 'BUY') {
    return `${cx},${cy - 6} ${cx - 5.5},${cy + 4.5} ${cx + 5.5},${cy + 4.5}`
  }
  if (side === 'SELL') {
    return `${cx},${cy + 6} ${cx - 5.5},${cy - 4.5} ${cx + 5.5},${cy - 4.5}`
  }
  return `${cx},${cy - 6} ${cx + 5.5},${cy} ${cx},${cy + 6} ${cx - 5.5},${cy}`
}

function markerAriaLabel(cluster: TradeMarkerCluster, unit?: string): string {
  const unitSuffix = unit ? ` ${unit}` : ''
  if (cluster.trades.length === 1) {
    const trade = cluster.trades[0]
    const verb = trade.side === 'BUY' ? 'Buy' : 'Sell'
    return `${verb} ${formatQuantity(trade.quantity)}${unitSuffix} at ${formatPrice(trade.price)}`
  }
  return `${cluster.trades.length} trades`
}

export function TradeMarkers({ markers, unit, hoveredId, onHover }: MarkersProps) {
  if (markers.length === 0) {
    return null
  }

  return (
    <g className="trade-markers" data-testid="trade-markers-layer">
      {markers.map((cluster) => {
        const isActive = hoveredId === cluster.id
        const sideClass = cluster.side.toLowerCase()
        return (
          <g
            key={cluster.id}
            className={`trade-marker ${sideClass}${isActive ? ' active' : ''}`}
            role="button"
            tabIndex={0}
            aria-label={markerAriaLabel(cluster, unit)}
            onPointerEnter={() => onHover(cluster)}
            onPointerLeave={() => onHover(null)}
            onFocus={() => onHover(cluster)}
            onBlur={() => onHover(null)}
          >
            <circle className="trade-hit" cx={cluster.x} cy={cluster.y} r={11} />
            {isActive && <circle className="trade-halo" cx={cluster.x} cy={cluster.y} r={9} />}
            <polygon className="trade-shape" points={markerPoints(cluster.side, cluster.x, cluster.y)} />
            {cluster.trades.length > 1 && (
              <text className="trade-count" x={cluster.x + 8} y={cluster.y - 5}>
                ×{cluster.trades.length}
              </text>
            )}
          </g>
        )
      })}
    </g>
  )
}

type TooltipProps = {
  cluster: TradeMarkerCluster
  unit?: string
  formatX: (time: number) => string
  width: number
}

export function TradeMarkerTooltip({ cluster, unit, formatX, width }: TooltipProps) {
  const unitSuffix = unit ? ` ${unit}` : ''
  const shown = cluster.trades.slice(0, MAX_TOOLTIP_TRADES)
  const hiddenCount = cluster.trades.length - shown.length

  return (
    <div
      className="tooltip trade-tooltip"
      data-testid="trade-tooltip"
      style={{
        left: Math.min(Math.max(cluster.x - 105, 0), Math.max(width - 230, 0)),
      }}
    >
      {shown.map((trade) => (
        <div key={trade.id} className="trade-tooltip-row">
          <div className="trade-tooltip-head">
            <strong className={trade.side === 'BUY' ? 'up' : 'down'}>{trade.side}</strong>
            <span className="muted">{formatX(Date.parse(trade.executedAt))}</span>
          </div>
          <span>
            {formatQuantity(trade.quantity)}
            {unitSuffix} @ {formatPrice(trade.price)}
          </span>
          {trade.realizedProfit !== null && (
            <span className="trade-tooltip-profit">
              <span className="muted">Profit: </span>
              <Change value={trade.realizedProfit} />
            </span>
          )}
        </div>
      ))}
      {hiddenCount > 0 && <span className="muted">+{hiddenCount} more</span>}
    </div>
  )
}
