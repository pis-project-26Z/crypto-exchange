import { render } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { AppVersion } from './AppVersion'

describe('AppVersion', () => {
  it('prefixes a release version with v', () => {
    const { container } = render(<AppVersion version="1.3.0" />)

    expect(container.textContent).toBe('v1.3.0')
  })

  it('shows a non-numeric version as it is', () => {
    const { container } = render(<AppVersion version="dev" />)

    expect(container.textContent).toBe('dev')
  })
})
