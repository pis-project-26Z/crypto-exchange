import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { fetchCurrentUser, login, logout } from './auth'

const fetchMock = vi.fn<typeof fetch>()

function clearCookie() {
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT'
}

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock)
  clearCookie()
})

afterEach(() => {
  fetchMock.mockReset()
  vi.unstubAllGlobals()
})

describe('login', () => {
  it('sends the credentials as a form with the CSRF token from the cookie', async () => {
    document.cookie = 'XSRF-TOKEN=token-123'
    fetchMock.mockResolvedValue(new Response(null, { status: 204 }))

    const result = await login('dev@example.com', 'devpassword')

    expect(result).toBe(true)
    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/auth/login')
    expect(init?.method).toBe('POST')
    expect(new Headers(init?.headers).get('X-XSRF-TOKEN')).toBe('token-123')
    expect(String(init?.body)).toBe('email=dev%40example.com&password=devpassword')
  })

  it('gets a CSRF cookie first when there is none', async () => {
    fetchMock.mockImplementationOnce(async () => {
      document.cookie = 'XSRF-TOKEN=fresh-token'
      return new Response(null, { status: 401 })
    })
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }))

    await login('dev@example.com', 'devpassword')

    expect(fetchMock.mock.calls[0][0]).toBe('/api/auth/me')
    expect(new Headers(fetchMock.mock.calls[1][1]?.headers).get('X-XSRF-TOKEN')).toBe('fresh-token')
  })

  it('returns false for wrong credentials', async () => {
    document.cookie = 'XSRF-TOKEN=token-123'
    fetchMock.mockResolvedValue(new Response(null, { status: 401 }))

    expect(await login('dev@example.com', 'wrong')).toBe(false)
  })

  it('throws on an unexpected response', async () => {
    document.cookie = 'XSRF-TOKEN=token-123'
    fetchMock.mockResolvedValue(new Response(null, { status: 500 }))

    await expect(login('dev@example.com', 'devpassword')).rejects.toThrow('500')
  })
})

describe('fetchCurrentUser', () => {
  it('returns the user when logged in', async () => {
    fetchMock.mockResolvedValue(Response.json({ id: 1, email: 'dev@example.com' }))

    expect(await fetchCurrentUser()).toEqual({ id: 1, email: 'dev@example.com' })
  })

  it('returns null without a session', async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 401 }))

    expect(await fetchCurrentUser()).toBeNull()
  })
})

describe('logout', () => {
  it('posts to the logout endpoint with the CSRF token', async () => {
    document.cookie = 'XSRF-TOKEN=token-123'
    fetchMock.mockResolvedValue(new Response(null, { status: 204 }))

    await logout()

    expect(fetchMock.mock.calls[0][0]).toBe('/api/auth/logout')
    expect(new Headers(fetchMock.mock.calls[0][1]?.headers).get('X-XSRF-TOKEN')).toBe('token-123')
  })
})
