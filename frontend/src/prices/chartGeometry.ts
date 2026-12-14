import { useLayoutEffect, useRef, useState, type RefObject } from 'react'

export const MARGIN = { top: 12, right: 92, bottom: 26, left: 0 }
export const Y_TICKS = 4
const VOLUME_GAP = 14
const VOLUME_RATIO = 0.25
const VOLUME_MIN_HEIGHT = 56
const VOLUME_MAX_HEIGHT = 110

export type PlotLayout = {
  plotWidth: number
  priceTop: number
  priceHeight: number
  volumeTop: number
  volumeHeight: number
  totalPlotHeight: number
}

export type YAxisScale = {
  yMin: number
  yMax: number
  ticks: number[]
}

export function niceStep(range: number, count: number): number {
  const rough = range / count
  const magnitude = 10 ** Math.floor(Math.log10(rough))
  const normalized = rough / magnitude
  const nice = normalized < 1.5 ? 1 : normalized < 3 ? 2 : normalized < 7 ? 5 : 10
  return nice * magnitude
}

/**
 * Computes a clean Y-axis scale for [low, high]. If averageBuyPrice is within one visible span of
 * [low, high], includes it so the dashed entry line stays on-canvas while keeping the price series
 * occupying at least half of the vertical space.
 */
export function computeYAxis(low: number, high: number, averageBuyPrice?: number): YAxisScale {
  let effectiveLow = low
  let effectiveHigh = high
  if (averageBuyPrice !== undefined) {
    const span = high - low
    const tolerance = span > 0 ? span : Math.max(high * 0.01, 0.01)
    if (averageBuyPrice >= low - tolerance && averageBuyPrice <= high + tolerance) {
      effectiveLow = Math.min(effectiveLow, averageBuyPrice)
      effectiveHigh = Math.max(effectiveHigh, averageBuyPrice)
    }
  }

  // A flat line still gets some vertical room instead of a zero-height scale
  const padding =
    effectiveHigh > effectiveLow ? (effectiveHigh - effectiveLow) * 0.1 : Math.max(effectiveHigh * 0.0005, 0.01)
  const step = niceStep(effectiveHigh - effectiveLow + 2 * padding, Y_TICKS)
  const yMin = Math.floor((effectiveLow - padding) / step) * step
  const yMax = Math.ceil((effectiveHigh + padding) / step) * step
  const ticks: number[] = []
  for (let tick = yMin; tick <= yMax + step / 2; tick += step) {
    ticks.push(tick)
  }
  return { yMin, yMax, ticks }
}

export function splitPlotLayout(width: number, height: number, showVolume: boolean): PlotLayout {
  const plotWidth = Math.max(width - MARGIN.left - MARGIN.right, 1)
  const totalPlotHeight = Math.max(height - MARGIN.top - MARGIN.bottom, 1)

  if (!showVolume) {
    return {
      plotWidth,
      priceTop: MARGIN.top,
      priceHeight: totalPlotHeight,
      volumeTop: MARGIN.top + totalPlotHeight,
      volumeHeight: 0,
      totalPlotHeight,
    }
  }

  const volumeHeight = Math.min(VOLUME_MAX_HEIGHT, Math.max(VOLUME_MIN_HEIGHT, Math.round(totalPlotHeight * VOLUME_RATIO)))
  const priceHeight = Math.max(totalPlotHeight - volumeHeight - VOLUME_GAP, 40)
  const volumeTop = MARGIN.top + priceHeight + VOLUME_GAP
  return {
    plotWidth,
    priceTop: MARGIN.top,
    priceHeight,
    volumeTop,
    volumeHeight,
    totalPlotHeight,
  }
}

export function nearestIndexBy<T>(items: T[], target: number, getValue: (item: T) => number): number {
  let low = 0
  let high = items.length - 1
  while (low < high) {
    const middle = Math.floor((low + high) / 2)
    if (getValue(items[middle]) < target) {
      low = middle + 1
    } else {
      high = middle
    }
  }
  if (low > 0 && target - getValue(items[low - 1]) < getValue(items[low]) - target) {
    return low - 1
  }
  return low
}

export function useChartSize(): { containerRef: RefObject<HTMLDivElement | null>; width: number; height: number } {
  const containerRef = useRef<HTMLDivElement>(null)
  const [size, setSize] = useState({ width: 600, height: 300 })

  useLayoutEffect(() => {
    const container = containerRef.current
    if (!container || typeof ResizeObserver === 'undefined') {
      return
    }
    const observer = new ResizeObserver(([entry]) =>
      setSize({ width: entry.contentRect.width, height: Math.max(entry.contentRect.height, 200) }),
    )
    observer.observe(container)
    return () => observer.disconnect()
  }, [])

  return { containerRef, width: size.width, height: size.height }
}
