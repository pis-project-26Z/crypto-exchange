const DIGITS = ['0', '1', '2', '3', '4', '5', '6', '7', '8', '9']

/**
 * Shows a formatted number whose digits before the decimal point roll to their new value when it changes.
 * Digits are keyed from the right, so the ones place stays the same element as the number grows.
 */
export function TickerNumber({ text }: { text: string }) {
  const chars = [...text]
  const point = text.indexOf('.')
  return (
    <span className="ticker">
      <span className="sr-only">{text}</span>
      {chars.map((char, index) => {
        const position = chars.length - index
        return /\d/.test(char) ? (
          <span
            key={`d${position}`}
            className={point >= 0 && index > point ? 'ticker-digit instant' : 'ticker-digit'}
            aria-hidden="true"
          >
            <span className="ticker-strip" style={{ transform: `translateY(calc(-${Number(char)} * var(--digit-height)))` }}>
              {DIGITS.map((digit) => (
                <span key={digit}>{digit}</span>
              ))}
            </span>
          </span>
        ) : (
          <span key={`c${position}`} aria-hidden="true">
            {char}
          </span>
        )
      })}
    </span>
  )
}
