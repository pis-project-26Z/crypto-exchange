import { useCallback, useEffect, useState } from 'react'
import { fetchPortfolio, fetchTradesPage, type Portfolio, type TradeSide } from '../api/portfolio'
import { useCursorList } from '../api/useCursorList'

const PAGE_SIZE = 20

export function usePortfolio() {
  const [portfolio, setPortfolio] = useState<Portfolio | null>(null)
  const [tradeSideFilter, setTradeSideFilter] = useState<TradeSide | undefined>(undefined)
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

  const fetchTrades = useCallback(
    (cursor: string | undefined) => {
      void version
      return fetchTradesPage({ side: tradeSideFilter, cursor, limit: PAGE_SIZE })
    },
    [tradeSideFilter, version],
  )

  const {
    items: trades,
    hasMore: hasMoreTrades,
    loadingMore: loadingMoreTrades,
    loadMore: loadMoreTrades,
  } = useCursorList(fetchTrades)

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
