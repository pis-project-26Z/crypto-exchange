import { afterEach, describe, expect, it, vi } from 'vitest'
import { createAlert, deleteAlert, fetchAlerts } from './alerts'

afterEach(() => {
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; max-age=0'
})

describe('alerts api', () => {
  it('fetches, creates and deletes price alerts with CSRF header', async () => {
    document.cookie = 'XSRF-TOKEN=token-456'
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ data: [] }), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ id: 5 }), { status: 201 }))
      .mockResolvedValueOnce(new Response(null, { status: 204 }))
    vi.stubGlobal('fetch', fetchMock)

    expect(await fetchAlerts('ETHUSDT')).toEqual([])
    expect(fetchMock).toHaveBeenNthCalledWith(1, '/api/alerts?symbol=ETHUSDT')

    await createAlert({ symbol: 'ETHUSDT', condition: 'ABOVE', targetPrice: 3500 })
    expect(fetchMock.mock.calls[1][0]).toBe('/api/alerts')
    expect((fetchMock.mock.calls[1][1].headers as Headers).get('X-XSRF-TOKEN')).toBe('token-456')

    await deleteAlert(5)
    expect(fetchMock.mock.calls[2][0]).toBe('/api/alerts/5')
    expect(fetchMock.mock.calls[2][1].method).toBe('DELETE')
  })
})
