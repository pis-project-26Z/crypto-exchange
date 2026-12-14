export type FilterOption<T extends string> = {
  label: string
  value: T | undefined
}

export function FilterPills<T extends string>({
  ariaLabel,
  options,
  value,
  onChange,
}: {
  ariaLabel: string
  options: FilterOption<T>[]
  value: T | undefined
  onChange: (next: T | undefined) => void
}) {
  return (
    <div className="segmented" role="group" aria-label={ariaLabel}>
      {options.map((option) => (
        <button
          key={option.label}
          type="button"
          aria-pressed={value === option.value}
          onClick={() => onChange(option.value)}
        >
          {option.label}
        </button>
      ))}
    </div>
  )
}

export function LoadMoreButton({
  hasMore,
  loading,
  label,
  onClick,
}: {
  hasMore: boolean
  loading: boolean
  label: string
  onClick?: () => void
}) {
  if (!hasMore || !onClick) {
    return null
  }
  return (
    <div className="load-more-row">
      <button type="button" className="quiet" disabled={loading} onClick={onClick}>
        {loading ? 'Loading…' : label}
      </button>
    </div>
  )
}
