import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { TickerNumber } from './TickerNumber'

describe('TickerNumber', () => {
  it('keeps the readable number for screen readers and rolls each digit strip to its value', () => {
    const { container } = render(<TickerNumber text="$1,205.37" />)

    expect(screen.getByText('$1,205.37')).toBeTruthy()
    const strips = [...container.querySelectorAll<HTMLElement>('.ticker-strip')].map((strip) => strip.style.transform)
    expect(strips).toHaveLength(6)
    expect(strips[0]).toBe('translateY(calc(-1 * var(--digit-height)))')
    expect(strips[3]).toBe('translateY(calc(-5 * var(--digit-height)))')
  })

  it('only animates the digits before the decimal point', () => {
    const { container } = render(<TickerNumber text="$60.99" />)

    const cells = [...container.querySelectorAll('.ticker-digit')].map((cell) => cell.classList.contains('instant'))
    expect(cells).toEqual([false, false, true, true])
  })
})
