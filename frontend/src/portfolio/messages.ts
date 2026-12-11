const MESSAGES: Record<string, string> = {
  INSUFFICIENT_FUNDS: 'Not enough cash for this trade.',
  INSUFFICIENT_HOLDINGS: 'You do not hold that much of this currency.',
  AMOUNT_TOO_SMALL: 'The amount is too small for the smallest tradable quantity.',
  PRICE_UNAVAILABLE: 'No price for this currency yet, try again in a moment.',
  INVALID_ORDER: 'Enter a positive quantity or amount.',
  VALIDATION_FAILED: 'The order is not valid.',
}

export function tradeErrorMessage(code: string): string {
  return MESSAGES[code] ?? 'The trade could not be executed.'
}
