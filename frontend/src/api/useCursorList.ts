import { useCallback, useEffect, useState } from 'react'
import type { CursorPage } from './pagination'

function appendUnique<T extends { id: number }>(existing: T[], incoming: T[]): T[] {
  const seen = new Set(existing.map((item) => item.id))
  return [...existing, ...incoming.filter((item) => !seen.has(item.id))]
}

export function useCursorList<T extends { id: number }>(
  fetchPage: (cursor: string | undefined) => Promise<CursorPage<T>>,
  enabled = true,
) {
  const [items, setItems] = useState<T[]>([])
  const [nextCursor, setNextCursor] = useState<string | null>(null)
  const [hasMore, setHasMore] = useState(false)
  const [loadingMore, setLoadingMore] = useState(false)

  useEffect(() => {
    if (!enabled) {
      return
    }
    let active = true
    fetchPage(undefined)
      .then((page) => {
        if (active) {
          setItems(page.data)
          setHasMore(page.page.hasMore)
          setNextCursor(page.page.nextCursor)
        }
      })
      .catch(() => undefined)
    return () => {
      active = false
    }
  }, [fetchPage, enabled])

  const loadMore = useCallback(() => {
    if (!enabled || !nextCursor || loadingMore) {
      return
    }
    setLoadingMore(true)
    fetchPage(nextCursor)
      .then((page) => {
        setItems((current) => appendUnique(current, page.data))
        setHasMore(page.page.hasMore)
        setNextCursor(page.page.nextCursor)
      })
      .catch(() => undefined)
      .finally(() => setLoadingMore(false))
  }, [enabled, nextCursor, loadingMore, fetchPage])

  return { items, hasMore, loadingMore, loadMore }
}
