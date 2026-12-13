import { describe, expect, it } from 'vitest'
import { displayName, formatVolume } from './format'

describe('displayName', () => {
  it('names known currencies', () => {
    expect(displayName('ETHUSDT')).toBe('Ethereum (ETH)')
  })

  it('falls back to the base symbol', () => {
    expect(displayName('DOGEUSDT')).toBe('DOGE')
  })
})

describe('formatVolume', () => {
  it('formats small, regular and large volumes compactly', () => {
    expect(formatVolume(0.04567)).toBe('0.0457')
    expect(formatVolume(12.345)).toBe('12.35')
    expect(formatVolume(12_340)).toBe('12.34K')
    expect(formatVolume(2_500_000)).toBe('2.5M')
  })
})
