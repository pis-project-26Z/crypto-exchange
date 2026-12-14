import { describe, expect, it } from 'vitest'
import type { Trade } from '../api/portfolio'
import { buildTradeMarkers } from './tradeMarkers'

function makeTrade(id: number, side: 'BUY' | 'SELL', executedAt: string, price: number): Trade {
  return {
    id,
    symbol: 'BTCUSDT',
    side,
    quantity: 0.1,
    price,
    value: price * 0.1,
    fee: price * 0.0001,
    realizedProfit: side === 'SELL' ? 25 : null,
    executedAt,
  }
}

const at = (iso: string) => Date.parse(iso)
const firstTime = at('2026-12-04T12:00:00Z')
const lastTime = at('2026-12-04T13:00:00Z')
const x = (time: number) => ((time - firstTime) / (lastTime - firstTime)) * 600
const y = (price: number) => 200 - (price - 100) * 10

describe('buildTradeMarkers', () => {
  it('filters trades outside the visible time range and sorts chronologically', () => {
    const markers = buildTradeMarkers({
      trades: [
        makeTrade(1, 'BUY', '2026-12-04T11:55:00Z', 100),
        makeTrade(2, 'SELL', '2026-12-04T12:45:00Z', 110),
        makeTrade(3, 'BUY', '2026-12-04T12:15:00Z', 105),
        makeTrade(4, 'SELL', '2026-12-04T13:05:00Z', 112),
      ],
      firstTime,
      lastTime,
      x,
      y,
      minY: 10,
      maxY: 200,
    })

    expect(markers).toHaveLength(2)
    expect(markers[0].trades[0].id).toBe(3)
    expect(markers[0].side).toBe('BUY')
    expect(markers[1].trades[0].id).toBe(2)
    expect(markers[1].side).toBe('SELL')
  })

  it('clusters trades that land within the minimum pixel gap and marks mixed sides', () => {
    const markers = buildTradeMarkers({
      trades: [
        makeTrade(1, 'BUY', '2026-12-04T12:30:00Z', 105),
        makeTrade(2, 'SELL', '2026-12-04T12:30:20Z', 105.2),
      ],
      firstTime,
      lastTime,
      x,
      y,
      minY: 10,
      maxY: 200,
    })

    expect(markers).toHaveLength(1)
    expect(markers[0].side).toBe('MIXED')
    expect(markers[0].trades).toHaveLength(2)
  })

  it('clamps y coordinates inside the vertical bounds of the price pane', () => {
    const markers = buildTradeMarkers({
      trades: [
        makeTrade(1, 'BUY', '2026-12-04T12:10:00Z', 500),
        makeTrade(2, 'SELL', '2026-12-04T12:50:00Z', 1),
      ],
      firstTime,
      lastTime,
      x,
      y,
      minY: 16,
      maxY: 190,
    })

    expect(markers[0].y).toBe(16)
    expect(markers[1].y).toBe(190)
  })
})
