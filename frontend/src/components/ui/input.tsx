import type * as React from 'react'

import { cn } from '@/lib/utils'

/**
 * Text-like control: inset, darker than the surface, 2px outline that reads in sunlight.
 * Focus shows the global ink ring plus an ink border. font-normal because fields nest the input
 * inside their (bold) label.
 */
function Input({ className, type, ...props }: React.ComponentProps<'input'>) {
  return (
    <input
      type={type}
      data-slot="input"
      className={cn(
        'h-12 w-full min-w-0 rounded-control border-2 border-rule-strong bg-sunken px-3.5 text-lg font-normal text-ink',
        'transition-colors duration-150 placeholder:text-ink-4 hover:border-ink-3 focus:border-ink',
        'aria-invalid:border-alarm disabled:cursor-not-allowed disabled:opacity-50',
        className,
      )}
      {...props}
    />
  )
}

export { Input }
