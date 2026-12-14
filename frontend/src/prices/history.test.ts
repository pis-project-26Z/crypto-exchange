import { describe, expect, it } from 'vitest'
import type { Candle } from '../api/prices'
import { chartCandles, chartPoints, rangeStats } from './history'

function candle(openTime: string, close: number, overrides: Partial<Candle> = {}): Candle {
  return { openTime, open: close, high: close, low: close, close, volume: 1, ...overrides }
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

describe('chartCandles', () => {
  it('maps historical candles and synthesizes an in-progress candle from newer live ticks', () => {
    const result = chartCandles(
      [candle('2026-12-04T12:00:00Z', 100, { open: 98, high: 102, low: 97, volume: 4.5 })],
      [
        { time: at('2026-12-04T12:00:30Z'), price: 999 },
        { time: at('2026-12-04T12:01:10Z'), price: 105 },
        { time: at('2026-12-04T12:01:20Z'), price: 99 },
        { time: at('2026-12-04T12:01:30Z'), price: 103 },
      ],
      'HOUR',
    )

    expect(result).toEqual([
      {
        time: at('2026-12-04T12:00:00Z'),
        closeTime: at('2026-12-04T12:01:00Z'),
        open: 98,
        high: 102,
        low: 97,
        close: 100,
        volume: 4.5,
      },
      {
        time: at('2026-12-04T12:01:00Z'),
        closeTime: at('2026-12-04T12:02:00Z'),
        open: 100,
        high: 105,
        low: 99,
        close: 103,
        volume: null,
      },
    ])
  })

  it('returns only history when there are no newer live ticks', () => {
    const result = chartCandles([candle('2026-12-04T12:00:00Z', 100)], [], 'HOUR')

    expect(result).toHaveLength(1)
    expect(result[0].volume).toBe(1)
  })
})

describe('rangeStats', () => {
  it('returns null when there is neither history nor live prices', () => {
    expect(rangeStats([], [], 'HOUR')).toBeNull()
  })

  it('computes high, low and total volume across candles and newer live ticks', () => {
    const stats = rangeStats(
      [
        candle('2026-12-04T12:00:00Z', 100, { high: 104, low: 96, volume: 10 }),
        candle('2026-12-04T12:01:00Z', 102, { high: 105, low: 98, volume: 5.5 }),
      ],
      [
        { time: at('2026-12-04T12:01:30Z'), price: 500 },
        { time: at('2026-12-04T12:02:10Z'), price: 108 },
        { time: at('2026-12-04T12:02:20Z'), price: 95 },
      ],
      'HOUR',
    )

    expect(stats).toEqual({ high: 108, low: 95, volume: 15.5 })
  })
})
