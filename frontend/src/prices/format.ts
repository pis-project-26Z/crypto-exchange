const NAMES: Record<string, string> = {
  BTCUSDT: 'Bitcoin',
  ETHUSDT: 'Ethereum',
  SOLUSDT: 'Solana',
}

export function baseAsset(symbol: string): string {
  return symbol.replace(/USDT$/, '')
}

export function displayName(symbol: string): string {
  const name = NAMES[symbol]
  return name ? `${name} (${baseAsset(symbol)})` : baseAsset(symbol)
}

const priceFormat = new Intl.NumberFormat('en-US', {
  style: 'currency',
  currency: 'USD',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
})

export function formatPrice(price: number): string {
  return priceFormat.format(price)
}

const compactVolumeFormat = new Intl.NumberFormat('en-US', {
  notation: 'compact',
  maximumFractionDigits: 2,
})

const smallVolumeFormat = new Intl.NumberFormat('en-US', {
  maximumFractionDigits: 4,
})

const regularVolumeFormat = new Intl.NumberFormat('en-US', {
  maximumFractionDigits: 2,
})

export function formatVolume(volume: number): string {
  if (volume >= 1000) {
    return compactVolumeFormat.format(volume)
  }
  if (volume < 1) {
    return smallVolumeFormat.format(volume)
  }
  return regularVolumeFormat.format(volume)
}

export function formatQuantity(quantity: number): string {
  return quantity.toLocaleString('en-US', { maximumFractionDigits: 8 })
}

const percentFormat = new Intl.NumberFormat('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })

export function formatPercent(percent: number): string {
  return `${percentFormat.format(percent)}%`
}

const timeFormat = new Intl.DateTimeFormat('en-GB', {
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
})

export function formatTime(time: number): string {
  return timeFormat.format(time)
}

const dateTimeFormat = new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium', timeStyle: 'medium' })

export function formatDateTime(time: string): string {
  return dateTimeFormat.format(new Date(time))
}

const shortDateTimeFormat = new Intl.DateTimeFormat('en-GB', {
  day: 'numeric',
  month: 'short',
  hour: '2-digit',
  minute: '2-digit',
})

export function formatShortDateTime(time: number): string {
  return shortDateTimeFormat.format(time)
}
