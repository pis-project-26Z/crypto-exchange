import type { Portfolio } from '../api/portfolio'
import { displayName, formatPrice } from '../prices/format'
import { Change } from './Change'
import { valuePortfolio } from './valuation'

type Props = {
  portfolio: Portfolio
  prices: Record<string, number>
}

export function PortfolioSummary({ portfolio, prices }: Props) {
  const valuation = valuePortfolio(portfolio, prices)

  return (
    <section className="card" aria-label="Portfolio">
      <div className="stats">
        <div>
          <span className="muted">Cash</span>
          <strong>{formatPrice(portfolio.cash)}</strong>
        </div>
        <div>
          <span className="muted">Crypto</span>
          <strong>{formatPrice(valuation.holdingsValue)}</strong>
        </div>
        <div>
          <span className="muted">Total</span>
          <strong>{formatPrice(valuation.totalValue)}</strong>
        </div>
        <div>
          <span className="muted">Unrealized profit</span>
          <strong>
            <Change value={valuation.unrealizedProfit} />
          </strong>
        </div>
      </div>
      {valuation.holdings.length === 0 ? (
        <p className="muted">You do not hold any crypto yet.</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>Currency</th>
              <th>Quantity</th>
              <th>Avg. buy price</th>
              <th>Price</th>
              <th>Value</th>
              <th>Profit / loss</th>
            </tr>
          </thead>
          <tbody>
            {valuation.holdings.map(({ holding, price, value, profit, profitPercent }) => (
              <tr key={holding.symbol}>
                <td>{displayName(holding.symbol)}</td>
                <td className="number">{holding.quantity}</td>
                <td className="number">{formatPrice(holding.averagePrice)}</td>
                <td className="number">{price === undefined ? '–' : formatPrice(price)}</td>
                <td className="number">{value === undefined ? '–' : formatPrice(value)}</td>
                <td className="number">
                  {profit === undefined ? '–' : <Change value={profit} percent={profitPercent} />}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  )
}
