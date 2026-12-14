import { useState, type FormEvent } from 'react'
import { createAlert, deleteAlert, type AlertCondition, type AlertStatus, type PriceAlert } from '../api/alerts'
import {
  cancelOrder,
  type ConditionalOrder,
  type OrderFillTrigger,
  type OrderStatus,
  type OrderType,
} from '../api/orders'
import { TradeError } from '../api/portfolio'
import { tradeErrorMessage } from '../portfolio/messages'
import { baseAsset, formatDateTime, formatPrice } from '../prices/format'

type Props = {
  symbol: string
  orders: ConditionalOrder[]
  alerts: PriceAlert[]
  openOrderCount?: number
  activeAlertCount?: number
  orderStatusFilter?: OrderStatus
  onOrderStatusFilterChange?: (status: OrderStatus | undefined) => void
  alertStatusFilter?: AlertStatus
  onAlertStatusFilterChange?: (status: AlertStatus | undefined) => void
  hasMoreOrders?: boolean
  loadingMoreOrders?: boolean
  onLoadMoreOrders?: () => void
  hasMoreAlerts?: boolean
  loadingMoreAlerts?: boolean
  onLoadMoreAlerts?: () => void
  browserNotifications: boolean
  onToggleBrowserNotifications: () => void
  onChanged: () => void
}

const ORDER_STATUS_FILTERS: { label: string; value: OrderStatus | undefined }[] = [
  { label: 'All', value: undefined },
  { label: 'Open', value: 'OPEN' },
  { label: 'Filled', value: 'FILLED' },
  { label: 'Cancelled', value: 'CANCELLED' },
]

const ALERT_STATUS_FILTERS: { label: string; value: AlertStatus | undefined }[] = [
  { label: 'All', value: undefined },
  { label: 'Active', value: 'ACTIVE' },
  { label: 'Triggered', value: 'TRIGGERED' },
]

type Tab = 'orders' | 'alerts'

const ORDER_TYPE_LABELS: Record<OrderType, string> = {
  LIMIT_BUY: 'Limit Buy',
  LIMIT_SELL: 'Limit Sell',
  OCO: 'OCO (TP/SL)',
  TRAILING_STOP: 'Trailing Stop',
}

const TRIGGER_LABELS: Record<OrderFillTrigger, string> = {
  LIMIT: 'Filled',
  TAKE_PROFIT: 'Take-Profit',
  STOP_LOSS: 'Stop-Loss',
  TRAILING_STOP: 'Trailing Stop',
}

function formatQuantity(quantity: number): string {
  return quantity.toLocaleString('en-US', { maximumFractionDigits: 8 })
}

function describeCondition(order: ConditionalOrder): string {
  if (order.type === 'LIMIT_BUY' && order.targetPrice !== null) {
    return `≤ ${formatPrice(order.targetPrice)}`
  }
  if (order.type === 'LIMIT_SELL' && order.targetPrice !== null) {
    return `≥ ${formatPrice(order.targetPrice)}`
  }
  if (order.type === 'OCO' && order.targetPrice !== null && order.stopPrice !== null) {
    return `TP ${formatPrice(order.targetPrice)} / SL ${formatPrice(order.stopPrice)}`
  }
  if (order.type === 'TRAILING_STOP' && order.trailPercent !== null && order.stopPrice !== null) {
    return `-${order.trailPercent}% (stop ${formatPrice(order.stopPrice)})`
  }
  return '–'
}

export function OrdersAndAlertsPanel({
  symbol,
  orders,
  alerts,
  openOrderCount,
  activeAlertCount,
  orderStatusFilter,
  onOrderStatusFilterChange,
  alertStatusFilter,
  onAlertStatusFilterChange,
  hasMoreOrders = false,
  loadingMoreOrders = false,
  onLoadMoreOrders,
  hasMoreAlerts = false,
  loadingMoreAlerts = false,
  onLoadMoreAlerts,
  browserNotifications,
  onToggleBrowserNotifications,
  onChanged,
}: Props) {
  const base = baseAsset(symbol)
  const [tab, setTab] = useState<Tab>('orders')
  const [condition, setCondition] = useState<AlertCondition>('ABOVE')
  const [targetInput, setTargetInput] = useState('')
  const [busyId, setBusyId] = useState<string | null>(null)
  const [submittingAlert, setSubmittingAlert] = useState(false)
  const [feedback, setFeedback] = useState<{ text: string; error: boolean } | null>(null)

  const resolvedOpenOrderCount = openOrderCount ?? orders.filter((order) => order.status === 'OPEN').length
  const resolvedActiveAlertCount = activeAlertCount ?? alerts.filter((alert) => alert.status === 'ACTIVE').length

  const onCancelOrder = async (orderId: number) => {
    setBusyId(`order-${orderId}`)
    setFeedback(null)
    try {
      await cancelOrder(orderId)
      onChanged()
    } catch (error) {
      const code = error instanceof TradeError ? error.code : 'UNKNOWN'
      setFeedback({ text: tradeErrorMessage(code), error: true })
    } finally {
      setBusyId(null)
    }
  }

  const onCreateAlert = async (event: FormEvent) => {
    event.preventDefault()
    const targetPrice = Number(targetInput.replace(',', '.'))
    setSubmittingAlert(true)
    setFeedback(null)
    try {
      await createAlert({ symbol, condition, targetPrice })
      setTargetInput('')
      setFeedback({
        text: `Alert set: notify when ${base} is ${condition === 'ABOVE' ? 'at or above' : 'at or below'} ${formatPrice(targetPrice)}.`,
        error: false,
      })
      onChanged()
    } catch (error) {
      const code = error instanceof TradeError ? error.code : 'UNKNOWN'
      setFeedback({ text: tradeErrorMessage(code), error: true })
    } finally {
      setSubmittingAlert(false)
    }
  }

  const onDeleteAlert = async (alertId: number) => {
    setBusyId(`alert-${alertId}`)
    setFeedback(null)
    try {
      await deleteAlert(alertId)
      onChanged()
    } catch (error) {
      const code = error instanceof TradeError ? error.code : 'UNKNOWN'
      setFeedback({ text: tradeErrorMessage(code), error: true })
    } finally {
      setBusyId(null)
    }
  }

  return (
    <section className="orders-panel" aria-label="Orders and price alerts">
      <div className="orders-panel-head">
        <div className="segmented" role="group" aria-label="Panel section">
          <button type="button" aria-pressed={tab === 'orders'} onClick={() => setTab('orders')}>
            Orders ({resolvedOpenOrderCount})
          </button>
          <button type="button" aria-pressed={tab === 'alerts'} onClick={() => setTab('alerts')}>
            Price alerts ({resolvedActiveAlertCount})
          </button>
        </div>
        <div className="panel-head-controls">
          {tab === 'orders' && onOrderStatusFilterChange && (
            <div className="segmented" role="group" aria-label="Filter orders by status">
              {ORDER_STATUS_FILTERS.map((option) => (
                <button
                  key={option.label}
                  type="button"
                  aria-pressed={orderStatusFilter === option.value}
                  onClick={() => onOrderStatusFilterChange(option.value)}
                >
                  {option.label}
                </button>
              ))}
            </div>
          )}
          {tab === 'alerts' && onAlertStatusFilterChange && (
            <div className="segmented" role="group" aria-label="Filter alerts by status">
              {ALERT_STATUS_FILTERS.map((option) => (
                <button
                  key={option.label}
                  type="button"
                  aria-pressed={alertStatusFilter === option.value}
                  onClick={() => onAlertStatusFilterChange(option.value)}
                >
                  {option.label}
                </button>
              ))}
            </div>
          )}
          {tab === 'alerts' && typeof Notification !== 'undefined' && (
            <button
              type="button"
              className="quiet browser-notif-toggle"
              aria-pressed={browserNotifications}
              onClick={onToggleBrowserNotifications}
            >
              {browserNotifications ? 'Browser alerts: On' : 'Enable browser alerts'}
            </button>
          )}
        </div>
      </div>

      {feedback && (
        <p className={`panel-feedback ${feedback.error ? 'error' : 'up'}`} role={feedback.error ? 'alert' : 'status'}>
          {feedback.text}
        </p>
      )}

      {tab === 'orders' ? (
        orders.length === 0 ? (
          <p className="muted panel-empty">
            No {base} orders yet. Switch the order ticket to Limit, OCO or Trailing to place one.
          </p>
        ) : (
          <>
          <table>
            <thead>
              <tr>
                <th>Type</th>
                <th>Trigger</th>
                <th className="number">Quantity</th>
                <th className="number">Reserved</th>
                <th>Status</th>
                <th className="number">Action</th>
              </tr>
            </thead>
            <tbody>
              {orders.map((order) => (
                <tr key={order.id}>
                  <td>
                    <span className={`badge ${order.type === 'LIMIT_BUY' ? 'up' : 'down'}`}>
                      {ORDER_TYPE_LABELS[order.type]}
                    </span>
                  </td>
                  <td>{describeCondition(order)}</td>
                  <td className="number">
                    {formatQuantity(order.quantity)} {base}
                  </td>
                  <td className="number">
                    {order.status !== 'OPEN'
                      ? '–'
                      : order.reservedCash > 0
                        ? formatPrice(order.reservedCash)
                        : `${formatQuantity(order.reservedQuantity)} ${base}`}
                  </td>
                  <td>
                    {order.status === 'FILLED' && order.filledPrice !== null
                      ? `${order.filledTrigger ? TRIGGER_LABELS[order.filledTrigger] : 'Filled'} @ ${formatPrice(order.filledPrice)}`
                      : order.status === 'OPEN'
                        ? 'Open'
                        : 'Cancelled'}
                  </td>
                  <td className="number">
                    {order.status === 'OPEN' ? (
                      <button
                        type="button"
                        className="danger small-action"
                        disabled={busyId === `order-${order.id}`}
                        onClick={() => void onCancelOrder(order.id)}
                      >
                        Cancel
                      </button>
                    ) : (
                      <span className="muted">{formatDateTime(order.filledAt ?? order.createdAt)}</span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          {hasMoreOrders && onLoadMoreOrders && (
            <div className="load-more-row">
              <button type="button" className="quiet" disabled={loadingMoreOrders} onClick={onLoadMoreOrders}>
                {loadingMoreOrders ? 'Loading…' : 'Load more orders'}
              </button>
            </div>
          )}
          </>
        )
      ) : (
        <div className="alerts-tab">
          <form className="alert-form" onSubmit={onCreateAlert} aria-label={`${base} price alert`}>
            <div className="segmented" role="group" aria-label="Alert condition">
              <button type="button" aria-pressed={condition === 'ABOVE'} onClick={() => setCondition('ABOVE')}>
                Above ≥
              </button>
              <button type="button" aria-pressed={condition === 'BELOW'} onClick={() => setCondition('BELOW')}>
                Below ≤
              </button>
            </div>
            <input
              aria-label="Alert target price in USD"
              inputMode="decimal"
              required
              placeholder="Target price (USD)"
              value={targetInput}
              onChange={(event) => setTargetInput(event.target.value)}
            />
            <button type="submit" className="primary" disabled={submittingAlert}>
              Add alert
            </button>
          </form>

          {alerts.length === 0 ? (
            <p className="muted panel-empty">No {base} price alerts yet.</p>
          ) : (
            <>
              <table>
                <thead>
                  <tr>
                    <th>Condition</th>
                    <th className="number">Target price</th>
                    <th>Status</th>
                    <th className="number">Action</th>
                  </tr>
                </thead>
                <tbody>
                  {alerts.map((alert) => (
                    <tr key={alert.id}>
                      <td>{alert.condition === 'ABOVE' ? 'Rises to ≥' : 'Drops to ≤'}</td>
                      <td className="number">{formatPrice(alert.targetPrice)}</td>
                      <td>
                        {alert.status === 'TRIGGERED' && alert.triggeredPrice !== null
                          ? `Triggered @ ${formatPrice(alert.triggeredPrice)}`
                          : 'Active'}
                      </td>
                      <td className="number">
                        <button
                          type="button"
                          className="danger small-action"
                          disabled={busyId === `alert-${alert.id}`}
                          onClick={() => void onDeleteAlert(alert.id)}
                        >
                          Delete
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              {hasMoreAlerts && onLoadMoreAlerts && (
                <div className="load-more-row">
                  <button type="button" className="quiet" disabled={loadingMoreAlerts} onClick={onLoadMoreAlerts}>
                    {loadingMoreAlerts ? 'Loading…' : 'Load more alerts'}
                  </button>
                </div>
              )}
            </>
          )}
        </div>
      )}
    </section>
  )
}
