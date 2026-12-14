import { afterEach, describe, expect, it, vi } from 'vitest'
import { TradeError } from './portfolio'
import { cancelOrder, createOrder, fetchOrders, fetchOrdersPage } from './orders'

afterEach(() => {
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; max-age=0'
})

describe('orders api', () => {
  it('fetches, creates and cancels conditional orders with CSRF header', async () => {
    document.cookie = 'XSRF-TOKEN=token-123'
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(
        new Response(JSON.stringify({ data: [], page: { limit: 20, hasMore: false, nextCursor: null } }), { status: 200 }),
      )
      .mockResolvedValueOnce(
        new Response(JSON.stringify({ data: [], page: { limit: 5, hasMore: true, nextCursor: 'ord-2' } }), { status: 200 }),
      )
      .mockResolvedValueOnce(new Response(JSON.stringify({ id: 1 }), { status: 201 }))
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
    vi.stubGlobal('fetch', fetchMock)

    expect(await fetchOrders('BTCUSDT')).toEqual([])
    expect(fetchMock).toHaveBeenNthCalledWith(1, '/api/orders?symbol=BTCUSDT')

    const page = await fetchOrdersPage({ symbol: 'BTCUSDT', status: 'OPEN', cursor: 'ord-1', limit: 5 })
    expect(page.page).toEqual({ limit: 5, hasMore: true, nextCursor: 'ord-2' })
    expect(fetchMock).toHaveBeenNthCalledWith(2, '/api/orders?symbol=BTCUSDT&status=OPEN&cursor=ord-1&limit=5')

    await createOrder({ symbol: 'BTCUSDT', type: 'LIMIT_BUY', targetPrice: 58000, quantity: 0.1 })
    expect(fetchMock.mock.calls[2][0]).toBe('/api/orders')
    expect((fetchMock.mock.calls[2][1].headers as Headers).get('X-XSRF-TOKEN')).toBe('token-123')

    await cancelOrder(1)
    expect(fetchMock.mock.calls[3][0]).toBe('/api/orders/1')
    expect(fetchMock.mock.calls[3][1].method).toBe('DELETE')
  })

  it('throws readable errors when order requests fail', async () => {
    document.cookie = 'XSRF-TOKEN=token-123'
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(new Response(null, { status: 500 }))
      .mockResolvedValueOnce(
        new Response(JSON.stringify({ code: 'INSUFFICIENT_FUNDS', message: 'Not enough cash' }), { status: 422 }),
      )
      .mockResolvedValueOnce(new Response('bad', { status: 409 }))
    vi.stubGlobal('fetch', fetchMock)

    await expect(fetchOrders()).rejects.toThrow('Unexpected response 500')
    await expect(createOrder({ symbol: 'BTCUSDT', type: 'LIMIT_BUY', targetPrice: 58000, quantity: 1 })).rejects.toThrow(
      TradeError,
    )
    await expect(cancelOrder(9)).rejects.toMatchObject({ code: 'UNKNOWN' })
  })
})
