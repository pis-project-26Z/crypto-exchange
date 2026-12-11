import { useEffect, useState } from 'react'

export type Route = { page: 'market'; symbol: string | null } | { page: 'portfolio' }

export function parseRoute(hash: string): Route {
  if (hash === '#/portfolio') {
    return { page: 'portfolio' }
  }
  const market = /^#\/market\/([A-Z0-9]+)$/.exec(hash)
  return { page: 'market', symbol: market ? market[1] : null }
}

export function routeHash(route: Route): string {
  return route.page === 'portfolio' ? '#/portfolio' : `#/market/${route.symbol ?? ''}`
}

export function useHashRoute(): [Route, (route: Route) => void] {
  const [route, setRoute] = useState(() => parseRoute(window.location.hash))

  useEffect(() => {
    const onHashChange = () => setRoute(parseRoute(window.location.hash))
    window.addEventListener('hashchange', onHashChange)
    return () => window.removeEventListener('hashchange', onHashChange)
  }, [])

  const navigate = (next: Route) => {
    window.location.hash = routeHash(next)
    setRoute(next)
  }
  return [route, navigate]
}
