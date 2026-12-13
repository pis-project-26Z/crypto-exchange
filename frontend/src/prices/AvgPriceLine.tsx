import { formatPrice } from './format'

type Props = {
  averageBuyPrice: number
  yMin: number
  yMax: number
  plotLeft: number
  plotWidth: number
  priceTop: number
  priceHeight: number
  y: (price: number) => number
}

/**
 * Draws the user's average purchase price as a horizontal dashed break-even line across the price pane.
 * When the entry price sits far outside the visible range, pins a compact directional tag instead of
 * distorting the price axis.
 */
export function AvgPriceLine({ averageBuyPrice, yMin, yMax, plotLeft, plotWidth, priceTop, priceHeight, y }: Props) {
  const formatted = formatPrice(averageBuyPrice)

  if (averageBuyPrice < yMin || averageBuyPrice > yMax) {
    const isAbove = averageBuyPrice > yMax
    const label = `${isAbove ? '▲' : '▼'} Avg ${formatted}`
    const badgeY = isAbove ? priceTop + 13 : priceTop + priceHeight - 6
    return (
      <g className="avg-line offscale" data-testid="avg-price-offscale">
        <text className="avg-label" x={plotLeft + 4} y={badgeY}>
          {label}
        </text>
      </g>
    )
  }

  const lineY = y(averageBuyPrice)
  const labelAbove = lineY - priceTop >= 18
  const labelY = labelAbove ? lineY - 5 : lineY + 13

  return (
    <g className="avg-line" data-testid="avg-price-line">
      <line x1={plotLeft} x2={plotLeft + plotWidth} y1={lineY} y2={lineY} />
      <text className="avg-label" x={plotLeft + 4} y={labelY}>
        Avg {formatted}
      </text>
    </g>
  )
}
