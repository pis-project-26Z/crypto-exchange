import { useCallback, useEffect, useState } from 'react'
import { fetchPortfolio, fetchTradesPage, type Portfolio, type Trade, type TradeSide } from '../api/portfolio'

const PAGE_SIZE = 20

function appendUnique<T extends { id: number }>(existing: T[], incoming: T[]): T[] {
  const seen = new Set(existing.map((item) => item.id))
  return [...existing, ...incoming.filter((item) => !seen.has(item.id))]
}

export function usePortfolio() {
  const [portfolio, setPortfolio] = useState<Portfolio | null>(null)
  const [trades, setTrades] = useState<Trade[]>([])
  const [tradeSideFilter, setTradeSideFilter] = useState<TradeSide | undefined>(undefined)
  const [nextCursor, setNextCursor] = useState<string | null>(null)
  const [hasMoreTrades, setHasMoreTrades] = useState(false)
  const [loadingMoreTrades, setLoadingMoreTrades] = useState(false)
  const [version, setVersion] = useState(0)

  useEffect(() => {
    let active = true
    fetchPortfolio()
      .then((loadedPortfolio) => {
        if (active) {
          setPortfolio(loadedPortfolio)
        }
      })
      .catch(() => undefined)
    return () => {
      active = false
    }
  }, [version])

  useEffect(() => {
    let active = true
    fetchTradesPage({ side: tradeSideFilter, limit: PAGE_SIZE })
      .then((page) => {
        if (active) {
          setTrades(page.data)
          setHasMoreTrades(page.page.hasMore)
          setNextCursor(page.page.nextCursor)
        }
      })
      .catch(() => undefined)
    return () => {
      active = false
    }
  }, [version, tradeSideFilter])

  const loadMoreTrades = useCallback(() => {
    if (!nextCursor || loadingMoreTrades) {
      return
    }
    setLoadingMoreTrades(true)
    fetchTradesPage({ side: tradeSideFilter, cursor: nextCursor, limit: PAGE_SIZE })
      .then((page) => {
        setTrades((current) => appendUnique(current, page.data))
        setHasMoreTrades(page.page.hasMore)
        setNextCursor(page.page.nextCursor)
      })
      .catch(() => undefined)
      .finally(() => setLoadingMoreTrades(false))
  }, [nextCursor, loadingMoreTrades, tradeSideFilter])

  const reload = useCallback(() => setVersion((current) => current + 1), [])

  return {
    portfolio,
    trades,
    tradeSideFilter,
    setTradeSideFilter,
    hasMoreTrades,
    loadingMoreTrades,
    loadMoreTrades,
    reload,
  }
}
