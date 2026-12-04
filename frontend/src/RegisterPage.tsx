import { useState, type FormEvent } from 'react'
import { login, register, RegistrationError } from './api/auth'
import { AuthLayout } from './AuthLayout'

const MIN_PASSWORD_LENGTH = 8

const MESSAGES: Record<string, string> = {
  EMAIL_TAKEN: 'An account with this email already exists.',
  VALIDATION_FAILED: `Enter a valid email and a password of at least ${MIN_PASSWORD_LENGTH} characters.`,
}

type Props = {
  onLoggedIn: () => void
  onShowLogin: () => void
}

export function RegisterPage({ onLoggedIn, onShowLogin }: Props) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault()
    setSubmitting(true)
    setError(null)
    try {
      await register(email, password)
      // Registration does not log in, so log in right away with the same credentials
      if (await login(email, password)) {
        onLoggedIn()
      } else {
        onShowLogin()
      }
    } catch (caught) {
      const code = caught instanceof RegistrationError ? caught.code : 'UNKNOWN'
      setError(MESSAGES[code] ?? 'Could not create the account.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <AuthLayout
      footer={
        <>
          Already have an account?{' '}
          <button type="button" className="link" onClick={onShowLogin}>
            Log in
          </button>
        </>
      }
    >
      <form className="auth-form" onSubmit={onSubmit}>
        <h1>Create account</h1>
        <p className="muted">You start with $100,000 to trade with.</p>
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
            autoComplete="new-password"
            required
            minLength={MIN_PASSWORD_LENGTH}
            maxLength={72}
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
        </label>
        <button type="submit" className="primary" disabled={submitting}>
          {submitting ? 'Creating account…' : 'Create account'}
        </button>
      </form>
    </AuthLayout>
  )
}
