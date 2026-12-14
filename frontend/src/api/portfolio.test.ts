import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createTrade, fetchPortfolio, fetchTrades, fetchTradesPage, TradeError } from './portfolio'

const fetchMock = vi.fn<typeof fetch>()

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock)
  document.cookie = 'XSRF-TOKEN=token-123'
})

afterEach(() => {
  fetchMock.mockReset()
  vi.unstubAllGlobals()
})

describe('portfolio api', () => {
  it('loads the portfolio', async () => {
    fetchMock.mockResolvedValue(Response.json({ cash: 100000, holdings: [] }))

    expect(await fetchPortfolio()).toEqual({ cash: 100000, holdings: [] })
    expect(fetchMock.mock.calls[0][0]).toBe('/api/portfolio')
  })

  it('unwraps the trade list and supports cursor/filter query params', async () => {
    fetchMock
      .mockResolvedValueOnce(Response.json({ data: [{ id: 1 }], page: { limit: 20, hasMore: false, nextCursor: null } }))
      .mockResolvedValueOnce(Response.json({ data: [{ id: 2 }], page: { limit: 10, hasMore: true, nextCursor: 'abc' } }))

    expect(await fetchTrades()).toEqual([{ id: 1 }])
    expect(fetchMock.mock.calls[0][0]).toBe('/api/trades')

    const page = await fetchTradesPage({ symbol: 'BTCUSDT', side: 'BUY', cursor: 'cur-1', limit: 10 })
    expect(page.page).toEqual({ limit: 10, hasMore: true, nextCursor: 'abc' })
    expect(fetchMock.mock.calls[1][0]).toBe('/api/trades?symbol=BTCUSDT&side=BUY&cursor=cur-1&limit=10')
  })

  it('throws when loading fails', async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 401 }))

    await expect(fetchPortfolio()).rejects.toThrow('401')
  })

  it('posts a trade as JSON with the CSRF token', async () => {
    fetchMock.mockResolvedValue(Response.json({ id: 7, side: 'BUY' }, { status: 201 }))

    const trade = await createTrade({ symbol: 'BTCUSDT', side: 'BUY', amount: 500 })

    expect(trade.id).toBe(7)
    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/trades')
    expect(new Headers(init?.headers).get('X-XSRF-TOKEN')).toBe('token-123')
    expect(new Headers(init?.headers).get('Content-Type')).toBe('application/json')
    expect(JSON.parse(String(init?.body))).toEqual({ symbol: 'BTCUSDT', side: 'BUY', amount: 500 })
  })

  it('turns an error response into a TradeError with its code', async () => {
    fetchMock.mockResolvedValue(Response.json({ code: 'INSUFFICIENT_FUNDS', message: 'Not enough cash' }, { status: 422 }))

    await expect(createTrade({ symbol: 'BTCUSDT', side: 'BUY', amount: 1e9 })).rejects.toEqual(
      new TradeError('INSUFFICIENT_FUNDS', 'Not enough cash'),
    )
  })
})
