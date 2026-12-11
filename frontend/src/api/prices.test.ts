import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { fetchHistory } from './prices'

const fetchMock = vi.fn<typeof fetch>()

beforeEach(() => vi.stubGlobal('fetch', fetchMock))

afterEach(() => {
  fetchMock.mockReset()
  vi.unstubAllGlobals()
})

describe('fetchHistory', () => {
  it('asks for the range and unwraps the candles', async () => {
    const candle = { openTime: '2026-12-04T12:00:00Z', open: 1, high: 2, low: 1, close: 2, volume: 3 }
    fetchMock.mockResolvedValue(Response.json({ data: [candle] }))

    expect(await fetchHistory('BTCUSDT', 'DAY')).toEqual([candle])
    expect(fetchMock.mock.calls[0][0]).toBe('/api/prices/BTCUSDT/history?range=DAY')
  })

  it('throws when the request fails', async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 401 }))

    await expect(fetchHistory('BTCUSDT', 'HOUR')).rejects.toThrow('401')
  })
})
