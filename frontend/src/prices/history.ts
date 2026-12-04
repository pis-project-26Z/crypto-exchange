import type { Candle, HistoryRange } from '../api/prices'
import type { PricePoint } from './usePriceStream'

export const RANGES: { range: HistoryRange; label: string; candleMinutes: number }[] = [
  { range: 'HOUR', label: '1H', candleMinutes: 1 },
  { range: 'DAY', label: '24H', candleMinutes: 15 },
  { range: 'WEEK', label: '7D', candleMinutes: 60 },
]

/**
 * History gives one point per candle, at its close. Live prices continue the line after the last candle:
 * on the 1-hour chart every live point is kept, on longer ones only the latest, so the line stays readable.
 */
export function chartPoints(candles: Candle[], live: PricePoint[], range: HistoryRange): PricePoint[] {
  const candleMillis = (RANGES.find((option) => option.range === range)?.candleMinutes ?? 1) * 60_000
  const history = candles.map((candle) => ({ time: Date.parse(candle.openTime) + candleMillis, price: candle.close }))
  const lastHistoryTime = history.at(-1)?.time ?? -Infinity
  const newer = live.filter((point) => point.time > lastHistoryTime)
  const tail = range === 'HOUR' ? newer : newer.slice(-1)
  return [...history, ...tail]
}
