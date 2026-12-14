import type { Holding, Portfolio } from '../api/portfolio'

export type HoldingValuation = {
  holding: Holding
  price: number | undefined
  cost: number
  value: number | undefined
  profit: number | undefined
  profitPercent: number | undefined
}

export type PortfolioValuation = {
  holdings: HoldingValuation[]
  holdingsValue: number
  totalValue: number
  unrealizedProfit: number
}

// Holdings without a live price yet count at what they cost, so the total does not jump while prices load
export function valuePortfolio(portfolio: Portfolio, prices: Record<string, number>): PortfolioValuation {
  const holdings = portfolio.holdings.map((holding) => {
    const price = prices[holding.symbol]
    const cost = holding.quantity * holding.averagePrice
    const value = price === undefined ? undefined : holding.quantity * price
    const profit = value === undefined ? undefined : value - cost
    const profitPercent = profit === undefined ? undefined : (profit / cost) * 100
    return { holding, price, cost, value, profit, profitPercent }
  })
  const holdingsValue = holdings.reduce((sum, row) => sum + (row.value ?? row.cost), 0)
  const unrealizedProfit = holdings.reduce((sum, row) => sum + (row.profit ?? 0), 0)
  return {
    holdings,
    holdingsValue,
    totalValue: portfolio.cash + (portfolio.reservedCash ?? 0) + holdingsValue,
    unrealizedProfit,
  }
}
