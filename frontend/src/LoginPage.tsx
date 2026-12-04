import { useState, type FormEvent } from 'react'
import { login } from './api/auth'

type Props = {
  onLoggedIn: () => void
}

export function LoginPage({ onLoggedIn }: Props) {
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
        setError('Nieprawidłowy email lub hasło.')
      }
    } catch {
      setError('Nie udało się połączyć z serwerem.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <form className="login" onSubmit={onSubmit}>
      <h1>Zaloguj się</h1>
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
        Hasło
        <input
          type="password"
          autoComplete="current-password"
          required
          value={password}
          onChange={(e) => setPassword(e.target.value)}
        />
      </label>
      <button type="submit" className="primary" disabled={submitting}>
        {submitting ? 'Logowanie…' : 'Zaloguj'}
      </button>
    </form>
  )
}
