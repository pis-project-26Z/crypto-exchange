import type { Trade } from '../api/portfolio'
import { displayName, formatDateTime, formatPrice } from '../prices/format'
import { Change } from './Change'

export function TradeHistory({ trades }: { trades: Trade[] }) {
  return (
    <section aria-label="Trade history">
      <h2 className="section-title">Trade history</h2>
      {trades.length === 0 ? (
        <p className="muted">No trades yet. Your buys and sells will show up here.</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>Time</th>
              <th>Side</th>
              <th>Currency</th>
              <th className="number">Quantity</th>
              <th className="number">Price</th>
              <th className="number">Value</th>
              <th className="number">Fee</th>
              <th className="number">Realized profit</th>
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
                <td className="number">
                  {trade.realizedProfit === null ? '–' : <Change value={trade.realizedProfit} />}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  )
}
