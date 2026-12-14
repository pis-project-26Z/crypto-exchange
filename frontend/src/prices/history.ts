import type { Candle, HistoryRange } from '../api/prices'
import type { PricePoint } from './usePriceStream'

export const RANGES: { range: HistoryRange; label: string; candleMinutes: number }[] = [
  { range: 'HOUR', label: '1H', candleMinutes: 1 },
  { range: 'DAY', label: '24H', candleMinutes: 15 },
  { range: 'WEEK', label: '7D', candleMinutes: 60 },
]

export type ChartCandle = {
  time: number
  closeTime: number
  open: number
  high: number
  low: number
  close: number
  /** Volume traded during the candle; null for the in-progress candle built from live ticks. */
  volume: number | null
}

export type RangeStats = {
  high: number
  low: number
  volume: number
}

function candleDurationMillis(range: HistoryRange): number {
  return (RANGES.find((option) => option.range === range)?.candleMinutes ?? 1) * 60_000
}

/**
 * History gives one point per candle, at its close. Live prices continue the line after the last candle:
 * on the 1-hour chart every live point is kept, on longer ones only the latest, so the line stays readable.
 */
export function chartPoints(candles: Candle[], live: PricePoint[], range: HistoryRange): PricePoint[] {
  const candleMillis = candleDurationMillis(range)
  const history = candles.map((candle) => ({ time: Date.parse(candle.openTime) + candleMillis, price: candle.close }))
  const lastHistoryTime = history.at(-1)?.time ?? -Infinity
  const newer = live.filter((point) => point.time > lastHistoryTime)
  const tail = range === 'HOUR' ? newer : newer.slice(-1)
  return [...history, ...tail]
}

/**
 * Turns historical candles into plotted candles and appends an in-progress candle from newer live ticks
 * so candlestick charts keep ticking between history refreshes.
 */
export function chartCandles(candles: Candle[], live: PricePoint[], range: HistoryRange): ChartCandle[] {
  const candleMillis = candleDurationMillis(range)
  const history: ChartCandle[] = candles.map((candle) => {
    const time = Date.parse(candle.openTime)
    return {
      time,
      closeTime: time + candleMillis,
      open: candle.open,
      high: candle.high,
      low: candle.low,
      close: candle.close,
      volume: candle.volume,
    }
  })

  const lastCloseTime = history.at(-1)?.closeTime ?? -Infinity
  const newer = live.filter((point) => point.time > lastCloseTime)
  if (newer.length === 0) {
    return history
  }

  const open = history.at(-1)?.close ?? newer[0].price
  let high = open
  let low = open
  for (const point of newer) {
    if (point.price > high) high = point.price
    if (point.price < low) low = point.price
  }
  const time = history.length > 0 ? lastCloseTime : newer[0].time
  return [
    ...history,
    {
      time,
      closeTime: time + candleMillis,
      open,
      high,
      low,
      close: newer[newer.length - 1].price,
      volume: null,
    },
  ]
}

/**
 * High, low and total traded volume across the candles of the selected range, including newer live ticks.
 */
export function rangeStats(candles: Candle[], live: PricePoint[], range: HistoryRange): RangeStats | null {
  const candleMillis = candleDurationMillis(range)
  const lastCloseTime = candles.length > 0 ? Date.parse(candles[candles.length - 1].openTime) + candleMillis : -Infinity
  const newer = live.filter((point) => point.time > lastCloseTime)

  if (candles.length === 0 && newer.length === 0) {
    return null
  }

  let high = -Infinity
  let low = Infinity
  let volume = 0

  for (const candle of candles) {
    if (candle.high > high) high = candle.high
    if (candle.low < low) low = candle.low
    volume += candle.volume
  }
  for (const point of newer) {
    if (point.price > high) high = point.price
    if (point.price < low) low = point.price
  }

  return { high, low, volume }
}
