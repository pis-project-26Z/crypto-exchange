import type { User } from './api/auth'
import { PriceCard } from './prices/PriceCard'
import { usePriceStream } from './prices/usePriceStream'

type Props = {
  user: User
  onLogout: () => void
}

export function Dashboard({ user, onLogout }: Props) {
  const { series, connected } = usePriceStream()
  const symbols = Object.keys(series).sort()

  return (
    <div className="page">
      <header className="topbar">
        <div>
          <h1>Crypto Exchange</h1>
          <span className="muted">{connected ? 'Notowania na żywo' : 'Łączenie z notowaniami…'}</span>
        </div>
        <div>
          <span className="muted">{user.email}</span>{' '}
          <button type="button" onClick={onLogout}>
            Wyloguj
          </button>
        </div>
      </header>
      {symbols.length === 0 ? (
        <p className="muted">Czekam na pierwsze ceny…</p>
      ) : (
        <div className="charts">
          {symbols.map((symbol) => (
            <PriceCard key={symbol} symbol={symbol} points={series[symbol]} />
          ))}
        </div>
      )}
    </div>
  )
}
