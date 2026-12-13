# 4. Server-side sessions instead of JWT

Status: Accepted

## Context

Users log in with an email and a password. The web app is served from the same origin as the API (nginx forwards
`/api`), there is one backend instance and no other client of the API. Tokens in browser storage are exposed to any
script injected into the page, and JWTs cannot be revoked before they expire.

## Decision

- Spring Security form login with a server-side session; the browser holds only an `HttpOnly`, `SameSite=Lax`
  session cookie. Sessions expire after 30 minutes of inactivity.
- CSRF protection stays on, in Spring Security's single-page-app mode: the token is read from a cookie and sent back in
  a header on every change.
- Passwords are hashed with BCrypt through `DelegatingPasswordEncoder`, so the algorithm can be upgraded later.
- Unknown email and wrong password give the same answer, so the login form does not reveal who has an account.

## Consequences

- Logout and expiry take effect immediately; nothing secret is readable from JavaScript.
- Standard Spring Security behaviour, no custom token code.
- Sessions live in the memory of one backend: a restart logs everyone out, and running several backends would need a
  shared session store (for example Spring Session with JDBC).
