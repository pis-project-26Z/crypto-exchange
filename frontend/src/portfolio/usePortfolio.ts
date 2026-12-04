import { useCallback, useEffect, useState } from 'react'
import { fetchPortfolio, fetchTrades, type Portfolio, type Trade } from '../api/portfolio'

export function usePortfolio(): { portfolio: Portfolio | null; trades: Trade[]; reload: () => void } {
  const [portfolio, setPortfolio] = useState<Portfolio | null>(null)
  const [trades, setTrades] = useState<Trade[]>([])
  const [version, setVersion] = useState(0)

  useEffect(() => {
    let active = true
    Promise.all([fetchPortfolio(), fetchTrades()])
      .then(([loadedPortfolio, loadedTrades]) => {
        if (active) {
          setPortfolio(loadedPortfolio)
          setTrades(loadedTrades)
        }
      })
      .catch(() => undefined)
    return () => {
      active = false
    }
  }, [version])

  const reload = useCallback(() => setVersion((current) => current + 1), [])
  return { portfolio, trades, reload }
}
