import { describe, expect, it } from 'vitest'
import type { Candle } from '../api/prices'
import { chartPoints } from './history'

function candle(openTime: string, close: number): Candle {
  return { openTime, open: close, high: close, low: close, close, volume: 1 }
}

const at = (time: string) => Date.parse(time)

describe('chartPoints', () => {
  it('places each candle at its close and keeps every newer live point on the 1-hour chart', () => {
    const points = chartPoints(
      [candle('2026-12-04T12:00:00Z', 100), candle('2026-12-04T12:01:00Z', 101)],
      [
        { time: at('2026-12-04T12:01:30Z'), price: 999 },
        { time: at('2026-12-04T12:02:10Z'), price: 102 },
        { time: at('2026-12-04T12:02:10.500Z'), price: 103 },
      ],
      'HOUR',
    )

    expect(points).toEqual([
      { time: at('2026-12-04T12:01:00Z'), price: 100 },
      { time: at('2026-12-04T12:02:00Z'), price: 101 },
      { time: at('2026-12-04T12:02:10Z'), price: 102 },
      { time: at('2026-12-04T12:02:10.500Z'), price: 103 },
    ])
  })

  it('adds only the latest live point on longer charts', () => {
    const points = chartPoints(
      [candle('2026-12-04T12:00:00Z', 100)],
      [
        { time: at('2026-12-04T12:15:10Z'), price: 102 },
        { time: at('2026-12-04T12:15:11Z'), price: 103 },
      ],
      'DAY',
    )

    expect(points).toEqual([
      { time: at('2026-12-04T12:15:00Z'), price: 100 },
      { time: at('2026-12-04T12:15:11Z'), price: 103 },
    ])
  })

  it('shows live points alone while there is no history', () => {
    const live = [{ time: 1, price: 5 }, { time: 2, price: 6 }]

    expect(chartPoints([], live, 'HOUR')).toEqual(live)
  })
})
