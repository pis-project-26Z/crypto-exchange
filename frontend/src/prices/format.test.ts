import { describe, expect, it } from 'vitest'
import { displayName } from './format'

describe('displayName', () => {
  it('names known currencies', () => {
    expect(displayName('ETHUSDT')).toBe('Ethereum (ETH)')
  })

  it('falls back to the base symbol', () => {
    expect(displayName('DOGEUSDT')).toBe('DOGE')
  })
})
