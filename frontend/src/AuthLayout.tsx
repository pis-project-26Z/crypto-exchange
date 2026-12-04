import type { ReactNode } from 'react'

export function AuthLayout({ children, footer }: { children: ReactNode; footer: ReactNode }) {
  return (
    <main className="auth">
      <div className="auth-sheet">
        <p className="brand">Crypto Exchange</p>
        <p className="lead">Practice crypto trading with paper money at live Binance prices.</p>
        {children}
        <p className="switch">{footer}</p>
      </div>
    </main>
  )
}
