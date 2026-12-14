import type { Trade, TradeSide } from '../api/portfolio'
import { FilterPills, LoadMoreButton, type FilterOption } from '../pagination/ListControls'
import { displayName, formatDateTime, formatPrice } from '../prices/format'
import { Change } from './Change'

type Props = {
  trades: Trade[]
  sideFilter?: TradeSide
  onSideFilterChange?: (side: TradeSide | undefined) => void
  hasMore?: boolean
  loadingMore?: boolean
  onLoadMore?: () => void
}

const SIDE_FILTERS: FilterOption<TradeSide>[] = [
  { label: 'All', value: undefined },
  { label: 'Buy', value: 'BUY' },
  { label: 'Sell', value: 'SELL' },
]

export function TradeHistory({
  trades,
  sideFilter,
  onSideFilterChange,
  hasMore = false,
  loadingMore = false,
  onLoadMore,
}: Props) {
  return (
    <section aria-label="Trade history">
      <div className="section-head">
        <h2 className="section-title">Trade history</h2>
        {onSideFilterChange && (
          <FilterPills
            ariaLabel="Filter trades by side"
            options={SIDE_FILTERS}
            value={sideFilter}
            onChange={onSideFilterChange}
          />
        )}
      </div>
      {trades.length === 0 ? (
        <p className="muted">No trades yet. Your buys and sells will show up here.</p>
      ) : (
        <>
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
          <LoadMoreButton hasMore={hasMore} loading={loadingMore} label="Load more trades" onClick={onLoadMore} />
        </>
      )}
    </section>
  )
}
