import { useEffect, useState } from 'react'
import { fetchCurrentUser, logout, type User } from './api/auth'
import { Dashboard } from './Dashboard'
import { LoginPage } from './LoginPage'

type State = { status: 'loading' } | { status: 'anonymous' } | { status: 'loggedIn'; user: User }

function toState(user: User | null): State {
  return user ? { status: 'loggedIn', user } : { status: 'anonymous' }
}

function App() {
  const [state, setState] = useState<State>({ status: 'loading' })

  useEffect(() => {
    let active = true
    fetchCurrentUser()
      .then((user) => active && setState(toState(user)))
      .catch(() => active && setState({ status: 'anonymous' }))
    return () => {
      active = false
    }
  }, [])

  const onLoggedIn = async () => {
    setState(toState(await fetchCurrentUser()))
  }

  const onLogout = async () => {
    await logout()
    setState({ status: 'anonymous' })
  }

  if (state.status === 'loading') {
    return <p className="page muted">Ładowanie…</p>
  }
  if (state.status === 'anonymous') {
    return <LoginPage onLoggedIn={onLoggedIn} />
  }
  return <Dashboard user={state.user} onLogout={onLogout} />
}

export default App
