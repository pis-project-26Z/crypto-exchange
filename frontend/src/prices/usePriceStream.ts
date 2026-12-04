import { useEffect, useState } from 'react'

export type PricePoint = {
  time: number
  price: number
}

export type PriceSeries = Record<string, PricePoint[]>

type PriceEvent = {
  symbol: string
  price: number
  time: string
}

// 15 minutes of points at one point every 500 ms; older ones come from the history
export const MAX_POINTS = 1800

export function usePriceStream(): { series: PriceSeries; connected: boolean } {
  const [series, setSeries] = useState<PriceSeries>({})
  const [connected, setConnected] = useState(false)

  useEffect(() => {
    const source = new EventSource('/api/prices/stream')
    source.onopen = () => setConnected(true)
    source.onerror = () => setConnected(false)
    source.addEventListener('price', (event) => {
      const data = JSON.parse((event as MessageEvent<string>).data) as PriceEvent
      // The point's time is when it arrived, so the chart gets one evenly spaced point per update
      const point = { time: Date.now(), price: data.price }
      setSeries((previous) => ({
        ...previous,
        [data.symbol]: [...(previous[data.symbol] ?? []), point].slice(-MAX_POINTS),
      }))
    })
    return () => source.close()
  }, [])

  return { series, connected }
}
