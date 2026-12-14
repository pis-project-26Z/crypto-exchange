const CSRF_COOKIE = 'XSRF-TOKEN'
const CSRF_HEADER = 'X-XSRF-TOKEN'

export function readCookie(name: string): string | null {
  const prefix = `${name}=`
  const cookie = document.cookie.split('; ').find((part) => part.startsWith(prefix))
  return cookie ? decodeURIComponent(cookie.slice(prefix.length)) : null
}

// The backend sets the cookie on any response that does not have it yet, so a GET is enough to get one.
// It changes after login and logout, so it is read again before every request.
async function csrfToken(): Promise<string> {
  let token = readCookie(CSRF_COOKIE)
  if (!token) {
    await fetch('/api/auth/me')
    token = readCookie(CSRF_COOKIE)
  }
  if (!token) {
    throw new Error('No CSRF token from the server')
  }
  return token
}

export async function postWithCsrf(url: string, init: RequestInit = {}): Promise<Response> {
  const headers = new Headers(init.headers)
  headers.set(CSRF_HEADER, await csrfToken())
  return fetch(url, { ...init, method: 'POST', headers })
}

export async function deleteWithCsrf(url: string): Promise<Response> {
  const headers = new Headers()
  headers.set(CSRF_HEADER, await csrfToken())
  return fetch(url, { method: 'DELETE', headers })
}
