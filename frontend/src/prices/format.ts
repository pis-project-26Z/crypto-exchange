const NAMES: Record<string, string> = {
  BTCUSDT: 'Bitcoin',
  ETHUSDT: 'Ethereum',
  SOLUSDT: 'Solana',
}

export function displayName(symbol: string): string {
  const base = symbol.replace(/USDT$/, '')
  const name = NAMES[symbol]
  return name ? `${name} (${base})` : base
}

const priceFormat = new Intl.NumberFormat('pl-PL', {
  style: 'currency',
  currency: 'USD',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
})

export function formatPrice(price: number): string {
  return priceFormat.format(price)
}

const timeFormat = new Intl.DateTimeFormat('pl-PL', {
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
})

export function formatTime(time: number): string {
  return timeFormat.format(time)
}
