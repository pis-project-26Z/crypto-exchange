import type { ReactNode } from 'react'
import { displayName, formatPrice } from './format'
import { LineChart } from './LineChart'
import type { PricePoint } from './usePriceStream'

type Props = {
  symbol: string
  points: PricePoint[]
  children?: ReactNode
}

export function PriceCard({ symbol, points, children }: Props) {
  const name = displayName(symbol)
  const latest = points.at(-1)
  return (
    <section className="card" aria-label={name}>
      <div className="card-header">
        <h2>{name}</h2>
        <span className="price">{latest ? formatPrice(latest.price) : '–'}</span>
      </div>
      <LineChart points={points} label={name} />
      {children}
    </section>
  )
}
