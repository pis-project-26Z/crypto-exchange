export type HistoryRange = 'HOUR' | 'DAY' | 'WEEK'

export type Candle = {
  openTime: string
  open: number
  high: number
  low: number
  close: number
  volume: number
}

export async function fetchHistory(symbol: string, range: HistoryRange): Promise<Candle[]> {
  const url = `/api/prices/${encodeURIComponent(symbol)}/history?range=${range}`
  const response = await fetch(url)
  if (!response.ok) {
    throw new Error(`Unexpected response ${response.status} from ${url}`)
  }
  const list: { data: Candle[] } = await response.json()
  return list.data
}
