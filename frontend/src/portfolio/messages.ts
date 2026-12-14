const MESSAGES: Record<string, string> = {
  INSUFFICIENT_FUNDS: 'Not enough cash for this trade.',
  INSUFFICIENT_HOLDINGS: 'You do not hold enough available balance of this currency.',
  AMOUNT_TOO_SMALL: 'The amount is too small for the smallest tradable quantity.',
  PRICE_UNAVAILABLE: 'No price for this currency yet, try again in a moment.',
  INVALID_ORDER: 'Enter a positive target price and quantity or amount.',
  INVALID_ALERT: 'Enter a positive target price.',
  ORDER_NOT_OPEN: 'This order can no longer be cancelled.',
  ORDER_NOT_FOUND: 'Order not found.',
  ALERT_NOT_FOUND: 'Price alert not found.',
  VALIDATION_FAILED: 'The request is not valid.',
}

export function tradeErrorMessage(code: string): string {
  return MESSAGES[code] ?? 'The request could not be completed.'
}
