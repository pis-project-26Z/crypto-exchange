import { formatPercent, formatPrice } from '../prices/format'

export function Change({ value, percent }: { value: number; percent?: number }) {
  const direction = value > 0 ? 'up' : value < 0 ? 'down' : ''
  const arrow = value > 0 ? '▲' : value < 0 ? '▼' : ''
  const sign = value > 0 ? '+' : ''
  return (
    <span className={`change ${direction}`}>
      {arrow && <span aria-hidden="true">{arrow} </span>}
      {sign}
      {formatPrice(value)}
      {percent !== undefined && ` (${sign}${formatPercent(percent)})`}
    </span>
  )
}
