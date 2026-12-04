import type { ReactNode } from 'react'
import { displayName, formatPrice } from './format'
import { LineChart } from './LineChart'
import type { PricePoint } from './usePriceStream'

type Props = {
  symbol: string
  points: PricePoint[]
  price: number | undefined
  controls?: ReactNode
  formatX?: (time: number) => string
  children?: ReactNode
}

export function PriceCard({ symbol, points, price, controls, formatX, children }: Props) {
  const name = displayName(symbol)
  return (
    <section className="card" aria-label={name}>
      <div className="card-header">
        <h2>{name}</h2>
        {controls}
        <span className="price">{price === undefined ? '–' : formatPrice(price)}</span>
      </div>
      <LineChart points={points} label={name} formatX={formatX} />
      {children}
    </section>
  )
}
