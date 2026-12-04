import { useEffect, useState } from 'react'
import { fetchCurrentUser, logout, type User } from './api/auth'
import { Dashboard } from './Dashboard'
import { LoginPage } from './LoginPage'
import { RegisterPage } from './RegisterPage'

type State =
  | { status: 'loading' }
  | { status: 'anonymous'; page: 'login' | 'register' }
  | { status: 'loggedIn'; user: User }

function toState(user: User | null): State {
  return user ? { status: 'loggedIn', user } : { status: 'anonymous', page: 'login' }
}

function App() {
  const [state, setState] = useState<State>({ status: 'loading' })

  useEffect(() => {
    let active = true
    fetchCurrentUser()
      .then((user) => active && setState(toState(user)))
      .catch(() => active && setState({ status: 'anonymous', page: 'login' }))
    return () => {
      active = false
    }
  }, [])

  const onLoggedIn = async () => {
    setState(toState(await fetchCurrentUser()))
  }

  const onLogout = async () => {
    await logout()
    setState({ status: 'anonymous', page: 'login' })
  }

  if (state.status === 'loading') {
    return <p className="page muted">Loading…</p>
  }
  if (state.status === 'anonymous') {
    return state.page === 'login' ? (
      <LoginPage onLoggedIn={onLoggedIn} onShowRegister={() => setState({ status: 'anonymous', page: 'register' })} />
    ) : (
      <RegisterPage onLoggedIn={onLoggedIn} onShowLogin={() => setState({ status: 'anonymous', page: 'login' })} />
    )
  }
  return <Dashboard user={state.user} onLogout={onLogout} />
}

export default App
