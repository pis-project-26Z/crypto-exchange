import type { Trade } from '../api/portfolio'
import { displayName, formatDateTime, formatPrice } from '../prices/format'

export function TradeHistory({ trades }: { trades: Trade[] }) {
  return (
    <section className="card" aria-label="Trade history">
      <h2>Trade history</h2>
      {trades.length === 0 ? (
        <p className="muted">No trades yet.</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>Time</th>
              <th>Side</th>
              <th>Currency</th>
              <th>Quantity</th>
              <th>Price</th>
              <th>Value</th>
              <th>Fee</th>
              <th>Realized profit</th>
            </tr>
          </thead>
          <tbody>
            {trades.map((trade) => (
              <tr key={trade.id}>
                <td>{formatDateTime(trade.executedAt)}</td>
                <td>{trade.side === 'BUY' ? 'Buy' : 'Sell'}</td>
                <td>{displayName(trade.symbol)}</td>
                <td className="number">{trade.quantity}</td>
                <td className="number">{formatPrice(trade.price)}</td>
                <td className="number">{formatPrice(trade.value)}</td>
                <td className="number">{formatPrice(trade.fee)}</td>
                <td className="number">{trade.realizedProfit === null ? '–' : formatPrice(trade.realizedProfit)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  )
}
