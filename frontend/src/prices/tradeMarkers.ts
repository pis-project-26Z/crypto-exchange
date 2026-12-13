import type { Trade, TradeSide } from '../api/portfolio'

export type TradeMarkerCluster = {
  id: string
  x: number
  y: number
  side: TradeSide | 'MIXED'
  trades: Trade[]
}

type BuildOptions = {
  trades: Trade[]
  firstTime: number
  lastTime: number
  x: (time: number) => number
  y: (price: number) => number
  minY: number
  maxY: number
  minPixelGap?: number
}

function clamp(value: number, min: number, max: number): number {
  return Math.min(Math.max(value, min), max)
}

/**
 * Projects trades within the visible time window onto chart coordinates and merges
 * markers that sit within `minPixelGap` pixels of each other so dense trading stays legible.
 */
export function buildTradeMarkers({
  trades,
  firstTime,
  lastTime,
  x,
  y,
  minY,
  maxY,
  minPixelGap = 14,
}: BuildOptions): TradeMarkerCluster[] {
  const visible = trades
    .map((trade) => ({ trade, time: Date.parse(trade.executedAt) }))
    .filter(({ time }) => time >= firstTime && time <= lastTime)
    .sort((a, b) => a.time - b.time)

  const clusters: { sumX: number; sumY: number; trades: Trade[] }[] = []

  for (const { trade, time } of visible) {
    const px = x(time)
    const py = clamp(y(trade.price), minY, maxY)
    const previous = clusters.at(-1)

    if (previous) {
      const prevX = previous.sumX / previous.trades.length
      const prevY = previous.sumY / previous.trades.length
      if (Math.hypot(px - prevX, py - prevY) < minPixelGap) {
        previous.sumX += px
        previous.sumY += py
        previous.trades.push(trade)
        continue
      }
    }

    clusters.push({ sumX: px, sumY: py, trades: [trade] })
  }

  return clusters.map((cluster) => {
    const hasBuy = cluster.trades.some((trade) => trade.side === 'BUY')
    const hasSell = cluster.trades.some((trade) => trade.side === 'SELL')
    const side: TradeSide | 'MIXED' = hasBuy && hasSell ? 'MIXED' : hasBuy ? 'BUY' : 'SELL'
    return {
      id: cluster.trades.map((trade) => trade.id).join('-'),
      x: cluster.sumX / cluster.trades.length,
      y: cluster.sumY / cluster.trades.length,
      side,
      trades: cluster.trades,
    }
  })
}
