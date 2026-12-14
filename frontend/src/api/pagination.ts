export type PageInfo = {
  limit: number
  hasMore: boolean
  nextCursor: string | null
}

export type CursorPage<T> = {
  data: T[]
  page: PageInfo
}

export function buildQuery(params: Record<string, string | number | undefined>): string {
  const search = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== '') {
      search.set(key, String(value))
    }
  }
  const encoded = search.toString()
  return encoded ? `?${encoded}` : ''
}
