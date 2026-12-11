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
    <section aria-label="Holdings">
      <h2 className="section-title">Holdings</h2>
      {valuation.holdings.length === 0 ? (
        <p className="muted">You do not hold any crypto yet. Pick a currency at the top to buy some.</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>Currency</th>
              <th className="number">Quantity</th>
              <th className="number">Avg. buy price</th>
              <th className="number">Price</th>
              <th className="number">Value</th>
              <th className="number">Profit / loss</th>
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
