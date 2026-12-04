import { formatPercent, formatPrice } from '../prices/format'

export function Change({ value, percent }: { value: number; percent?: number }) {
  const direction = value > 0 ? 'up' : value < 0 ? 'down' : 'flat'
  const arrow = value > 0 ? '▲' : value < 0 ? '▼' : '■'
  return (
    <span className={`change ${direction}`}>
      {arrow} {formatPrice(value)}
      {percent !== undefined && ` (${formatPercent(percent)})`}
    </span>
  )
}
