import { useState, type FormEvent } from 'react'
import { login } from './api/auth'
import { AuthLayout } from './AuthLayout'

type Props = {
  onLoggedIn: () => void
  onShowRegister: () => void
}

export function LoginPage({ onLoggedIn, onShowRegister }: Props) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault()
    setSubmitting(true)
    setError(null)
    try {
      if (await login(email, password)) {
        onLoggedIn()
      } else {
        setError('Wrong email or password.')
      }
    } catch {
      setError('Could not reach the server.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <AuthLayout
      footer={
        <>
          No account yet?{' '}
          <button type="button" className="link" onClick={onShowRegister}>
            Create one
          </button>
        </>
      }
    >
      <form className="auth-form" onSubmit={onSubmit}>
        <h1>Log in</h1>
        {error && (
          <p className="error" role="alert">
            {error}
          </p>
        )}
        <label>
          Email
          <input type="email" autoComplete="username" required value={email} onChange={(e) => setEmail(e.target.value)} />
        </label>
        <label>
          Password
          <input
            type="password"
            autoComplete="current-password"
            required
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
        </label>
        <button type="submit" className="primary" disabled={submitting}>
          {submitting ? 'Logging in…' : 'Log in'}
        </button>
      </form>
    </AuthLayout>
  )
}
