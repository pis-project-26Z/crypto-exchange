import { postWithCsrf } from './http'

export type User = {
  id: number
  email: string
}

export class RegistrationError extends Error {
  readonly code: string

  constructor(code: string) {
    super(`Registration failed: ${code}`)
    this.code = code
  }
}

export async function fetchCurrentUser(): Promise<User | null> {
  const response = await fetch('/api/auth/me')
  if (response.status === 401) {
    return null
  }
  if (!response.ok) {
    throw new Error(`Unexpected response ${response.status} from /api/auth/me`)
  }
  return response.json()
}

export async function register(email: string, password: string): Promise<User> {
  const response = await postWithCsrf('/api/auth/register', {
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password }),
  })
  if (response.ok) {
    return response.json()
  }
  const error = await response.json().catch(() => null)
  throw new RegistrationError(error?.code ?? 'UNKNOWN')
}

export async function login(email: string, password: string): Promise<boolean> {
  const response = await postWithCsrf('/api/auth/login', {
    body: new URLSearchParams({ email, password }),
  })
  if (response.status === 401) {
    return false
  }
  if (!response.ok) {
    throw new Error(`Unexpected response ${response.status} from /api/auth/login`)
  }
  return true
}

export async function logout(): Promise<void> {
  await postWithCsrf('/api/auth/logout')
}
