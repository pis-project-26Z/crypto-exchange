import { afterEach, describe, expect, it, vi } from 'vitest'
import { cancelOrder, createOrder, fetchOrders } from './orders'

afterEach(() => {
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; max-age=0'
})

describe('orders api', () => {
  it('fetches, creates and cancels conditional orders with CSRF header', async () => {
    document.cookie = 'XSRF-TOKEN=token-123'
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ data: [] }), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ id: 1 }), { status: 201 }))
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
    vi.stubGlobal('fetch', fetchMock)

    expect(await fetchOrders('BTCUSDT')).toEqual([])
    expect(fetchMock).toHaveBeenNthCalledWith(1, '/api/orders?symbol=BTCUSDT')

    await createOrder({ symbol: 'BTCUSDT', type: 'LIMIT_BUY', targetPrice: 58000, quantity: 0.1 })
    expect(fetchMock.mock.calls[1][0]).toBe('/api/orders')
    expect((fetchMock.mock.calls[1][1].headers as Headers).get('X-XSRF-TOKEN')).toBe('token-123')

    await cancelOrder(1)
    expect(fetchMock.mock.calls[2][0]).toBe('/api/orders/1')
    expect(fetchMock.mock.calls[2][1].method).toBe('DELETE')
  })
})
