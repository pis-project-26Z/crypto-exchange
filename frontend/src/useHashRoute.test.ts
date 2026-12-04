import { describe, expect, it } from 'vitest'
import { parseRoute, routeHash } from './useHashRoute'

describe('hash routes', () => {
  it('reads the portfolio and market routes', () => {
    expect(parseRoute('#/portfolio')).toEqual({ page: 'portfolio' })
    expect(parseRoute('#/market/SOLUSDT')).toEqual({ page: 'market', symbol: 'SOLUSDT' })
  })

  it('falls back to the default market', () => {
    expect(parseRoute('')).toEqual({ page: 'market', symbol: null })
    expect(parseRoute('#/something-else')).toEqual({ page: 'market', symbol: null })
  })

  it('writes routes back to hashes', () => {
    expect(routeHash({ page: 'portfolio' })).toBe('#/portfolio')
    expect(routeHash({ page: 'market', symbol: 'BTCUSDT' })).toBe('#/market/BTCUSDT')
  })
})
