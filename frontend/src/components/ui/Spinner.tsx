import { cn } from '../../lib/cn'

const sizes = {
  sm: 'size-4 border-2',
  md: 'size-5 border-[2.5px]',
  lg: 'size-8 border-[3px]',
} as const

export interface SpinnerProps {
  size?: keyof typeof sizes
  /** Announced to screen readers. Omit when the spinner sits inside something already marked busy. */
  label?: string
  className?: string
}

/** Rotating arc in the current text colour. */
export function Spinner({ size = 'md', label, className }: SpinnerProps) {
  const ring = (
    <span
      aria-hidden="true"
      className={cn(
        'inline-block shrink-0 animate-spin rounded-full border-current/25 border-t-current',
        sizes[size],
        className,
      )}
    />
  )
  if (!label) return ring
  return (
    <span role="status" className="inline-flex items-center">
      {ring}
      <span className="sr-only">{label}</span>
    </span>
  )
}
