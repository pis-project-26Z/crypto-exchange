import { postWithCsrf } from './http'

export type User = {
  id: number
  email: string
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
