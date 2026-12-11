import { useEffect, useState } from 'react'
import { fetchHistory, type Candle, type HistoryRange } from '../api/prices'

const REFRESH_MILLIS = 60_000

// Refreshed every minute, so the history keeps up with the live points that are only kept for a few minutes
export function useHistory(symbol: string, range: HistoryRange): Candle[] {
  const [loaded, setLoaded] = useState<{ key: string; candles: Candle[] }>({ key: '', candles: [] })
  const key = `${symbol}/${range}`

  useEffect(() => {
    let active = true
    const load = () =>
      fetchHistory(symbol, range)
        .then((candles) => active && setLoaded({ key: `${symbol}/${range}`, candles }))
        .catch(() => undefined)
    void load()
    const timer = setInterval(() => void load(), REFRESH_MILLIS)
    return () => {
      active = false
      clearInterval(timer)
    }
  }, [symbol, range])

  return loaded.key === key ? loaded.candles : []
}
