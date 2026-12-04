import { act, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { fetchCurrentUser, logout } from './api/auth'
import App from './App'
import { FakeEventSource } from './test/FakeEventSource'

vi.mock('./api/auth', () => ({ fetchCurrentUser: vi.fn(), login: vi.fn(), logout: vi.fn() }))

beforeEach(() => {
  FakeEventSource.instances = []
  vi.stubGlobal('EventSource', FakeEventSource)
})

afterEach(() => {
  vi.unstubAllGlobals()
  vi.mocked(fetchCurrentUser).mockReset()
})

describe('App', () => {
  it('shows the login form without a session', async () => {
    vi.mocked(fetchCurrentUser).mockResolvedValue(null)

    render(<App />)

    expect(await screen.findByRole('heading', { name: 'Zaloguj się' })).toBeTruthy()
  })

  it('shows live price charts for a logged-in user', async () => {
    vi.mocked(fetchCurrentUser).mockResolvedValue({ id: 1, email: 'dev@example.com' })
    render(<App />)
    expect(await screen.findByText('dev@example.com')).toBeTruthy()

    const stream = FakeEventSource.instances[0]
    act(() => {
      stream.onopen?.()
      stream.emit('price', { symbol: 'BTCUSDT', price: 60123.45, time: '2026-12-03T12:00:00Z' })
      stream.emit('price', { symbol: 'BTCUSDT', price: 60130.1, time: '2026-12-03T12:00:00.500Z' })
    })

    expect(stream.url).toBe('/api/prices/stream')
    expect(screen.getByText('Notowania na żywo')).toBeTruthy()
    expect(screen.getByRole('heading', { name: 'Bitcoin (BTC)' })).toBeTruthy()
    expect(screen.getByRole('img', { name: /Bitcoin \(BTC\)/ })).toBeTruthy()
  })

  it('goes back to the login form after logging out', async () => {
    vi.mocked(fetchCurrentUser).mockResolvedValue({ id: 1, email: 'dev@example.com' })
    vi.mocked(logout).mockResolvedValue()
    render(<App />)

    fireEvent.click(await screen.findByRole('button', { name: 'Wyloguj' }))

    expect(await screen.findByRole('heading', { name: 'Zaloguj się' })).toBeTruthy()
    expect(FakeEventSource.instances[0].closed).toBe(true)
  })
})
