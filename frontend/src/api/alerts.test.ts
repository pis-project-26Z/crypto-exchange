import { afterEach, describe, expect, it, vi } from 'vitest'
import { TradeError } from './portfolio'
import { createAlert, deleteAlert, fetchAlerts, fetchAlertsPage } from './alerts'

afterEach(() => {
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; max-age=0'
})

describe('alerts api', () => {
  it('fetches, creates and deletes price alerts with CSRF header', async () => {
    document.cookie = 'XSRF-TOKEN=token-456'
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(
        new Response(JSON.stringify({ data: [], page: { limit: 20, hasMore: false, nextCursor: null } }), { status: 200 }),
      )
      .mockResolvedValueOnce(
        new Response(JSON.stringify({ data: [], page: { limit: 10, hasMore: true, nextCursor: 'al-2' } }), { status: 200 }),
      )
      .mockResolvedValueOnce(new Response(JSON.stringify({ id: 5 }), { status: 201 }))
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
    vi.stubGlobal('fetch', fetchMock)

    expect(await fetchAlerts('ETHUSDT')).toEqual([])
    expect(fetchMock).toHaveBeenNthCalledWith(1, '/api/alerts?symbol=ETHUSDT')

    const page = await fetchAlertsPage({ symbol: 'ETHUSDT', status: 'ACTIVE', cursor: 'al-1', limit: 10 })
    expect(page.page).toEqual({ limit: 10, hasMore: true, nextCursor: 'al-2' })
    expect(fetchMock).toHaveBeenNthCalledWith(2, '/api/alerts?symbol=ETHUSDT&status=ACTIVE&cursor=al-1&limit=10')

    await createAlert({ symbol: 'ETHUSDT', condition: 'ABOVE', targetPrice: 3500 })
    expect(fetchMock.mock.calls[2][0]).toBe('/api/alerts')
    expect((fetchMock.mock.calls[2][1].headers as Headers).get('X-XSRF-TOKEN')).toBe('token-456')

    await deleteAlert(5)
    expect(fetchMock.mock.calls[3][0]).toBe('/api/alerts/5')
    expect(fetchMock.mock.calls[3][1].method).toBe('DELETE')
  })

  it('throws readable errors when alert requests fail', async () => {
    document.cookie = 'XSRF-TOKEN=token-456'
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(new Response(null, { status: 503 }))
      .mockResolvedValueOnce(
        new Response(JSON.stringify({ code: 'INVALID_ALERT', message: 'Invalid price' }), { status: 400 }),
      )
      .mockResolvedValueOnce(new Response('not json', { status: 404 }))
    vi.stubGlobal('fetch', fetchMock)

    await expect(fetchAlerts()).rejects.toThrow('Unexpected response 503')
    await expect(createAlert({ symbol: 'ETHUSDT', condition: 'ABOVE', targetPrice: 0 })).rejects.toThrow(TradeError)
    await expect(deleteAlert(9)).rejects.toMatchObject({ code: 'UNKNOWN' })
  })
})
