import type * as React from 'react'

import { cn } from '@/lib/utils'

const sizes = {
  sm: 'size-4 border-2',
  md: 'size-5 border-[2.5px]',
  lg: 'size-8 border-[3px]',
} as const

/** Rotating arc in the current text colour. */
function Spinner({
  size = 'md',
  label,
  className,
  ...props
}: React.ComponentProps<'span'> & {
  size?: keyof typeof sizes
  /** Announced to screen readers. Omit when the spinner sits inside something already marked busy. */
  label?: string
}) {
  const ring = (
    <span
      data-slot="spinner"
      aria-hidden="true"
      className={cn(
        'inline-block shrink-0 animate-spin rounded-full border-current/25 border-t-current',
        sizes[size],
        className,
      )}
      {...props}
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

export { Spinner }
