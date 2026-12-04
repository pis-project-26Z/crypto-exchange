import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { login } from './api/auth'
import { LoginPage } from './LoginPage'

vi.mock('./api/auth', () => ({ login: vi.fn() }))

function submit(email: string, password: string) {
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: email } })
  fireEvent.change(screen.getByLabelText('Hasło'), { target: { value: password } })
  fireEvent.click(screen.getByRole('button', { name: 'Zaloguj' }))
}

afterEach(() => vi.mocked(login).mockReset())

describe('LoginPage', () => {
  it('calls onLoggedIn after a successful login', async () => {
    vi.mocked(login).mockResolvedValue(true)
    const onLoggedIn = vi.fn()
    render(<LoginPage onLoggedIn={onLoggedIn} />)

    submit('dev@example.com', 'devpassword')

    await waitFor(() => expect(onLoggedIn).toHaveBeenCalled())
    expect(login).toHaveBeenCalledWith('dev@example.com', 'devpassword')
  })

  it('shows an error for wrong credentials', async () => {
    vi.mocked(login).mockResolvedValue(false)
    render(<LoginPage onLoggedIn={vi.fn()} />)

    submit('dev@example.com', 'wrong')

    expect(await screen.findByRole('alert')).toHaveProperty('textContent', 'Nieprawidłowy email lub hasło.')
  })

  it('shows an error when the server cannot be reached', async () => {
    vi.mocked(login).mockRejectedValue(new Error('network'))
    render(<LoginPage onLoggedIn={vi.fn()} />)

    submit('dev@example.com', 'devpassword')

    expect(await screen.findByRole('alert')).toHaveProperty('textContent', 'Nie udało się połączyć z serwerem.')
  })
})
