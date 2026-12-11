import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { login, register, RegistrationError } from './api/auth'
import { RegisterPage } from './RegisterPage'

vi.mock('./api/auth', async (importOriginal) => ({
  ...(await importOriginal<typeof import('./api/auth')>()),
  register: vi.fn(),
  login: vi.fn(),
}))

function submit(email: string, password: string) {
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: email } })
  fireEvent.change(screen.getByLabelText('Password'), { target: { value: password } })
  fireEvent.submit(screen.getByRole('button', { name: 'Create account' }))
}

afterEach(() => {
  vi.mocked(register).mockReset()
  vi.mocked(login).mockReset()
})

describe('RegisterPage', () => {
  it('creates the account and logs in right away', async () => {
    vi.mocked(register).mockResolvedValue({ id: 1, email: 'new@example.com' })
    vi.mocked(login).mockResolvedValue(true)
    const onLoggedIn = vi.fn()
    render(<RegisterPage onLoggedIn={onLoggedIn} onShowLogin={vi.fn()} />)

    submit('new@example.com', 'correct-horse')

    await waitFor(() => expect(onLoggedIn).toHaveBeenCalled())
    expect(register).toHaveBeenCalledWith('new@example.com', 'correct-horse')
    expect(login).toHaveBeenCalledWith('new@example.com', 'correct-horse')
  })

  it('explains a taken email', async () => {
    vi.mocked(register).mockRejectedValue(new RegistrationError('EMAIL_TAKEN'))
    render(<RegisterPage onLoggedIn={vi.fn()} onShowLogin={vi.fn()} />)

    submit('dev@example.com', 'correct-horse')

    expect((await screen.findByRole('alert')).textContent).toBe('An account with this email already exists.')
    expect(login).not.toHaveBeenCalled()
  })

  it('links back to login', () => {
    const onShowLogin = vi.fn()
    render(<RegisterPage onLoggedIn={vi.fn()} onShowLogin={onShowLogin} />)

    fireEvent.click(screen.getByRole('button', { name: 'Log in' }))

    expect(onShowLogin).toHaveBeenCalled()
  })
})
