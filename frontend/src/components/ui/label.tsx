import { Label as LabelPrimitive } from 'radix-ui'
import type * as React from 'react'

import { cn } from '@/lib/utils'

/** Field label text: bold, one step below ink. Text stays selectable (no select-none). */
function Label({ className, ...props }: React.ComponentProps<typeof LabelPrimitive.Root>) {
  return (
    <LabelPrimitive.Root data-slot="label" className={cn('text-base font-bold text-ink-2', className)} {...props} />
  )
}

export { Label }
