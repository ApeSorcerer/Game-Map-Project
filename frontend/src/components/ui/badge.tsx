import { cva, type VariantProps } from 'class-variance-authority'
import { Slot } from 'radix-ui'
import type * as React from 'react'

import { cn } from '@/lib/utils'

const badgeVariants = cva(
  'inline-flex h-6 w-fit shrink-0 items-center gap-1 rounded-[0.3125rem] px-2 text-sm leading-none font-bold whitespace-nowrap [&_svg]:pointer-events-none [&_svg]:size-3.5',
  {
    variants: {
      variant: {
        neutral: 'bg-sunken text-ink-2 shadow-[inset_0_0_0_1px_var(--color-rule)]',
        /** Host */
        flag: 'bg-flag-soft text-flag-strong',
        /** You */
        beacon: 'bg-beacon-soft text-beacon-strong',
        go: 'bg-go-soft text-go-strong',
        caution: 'bg-caution-soft text-caution-strong',
        alarm: 'bg-alarm-soft text-alarm-strong',
      },
    },
    defaultVariants: {
      variant: 'neutral',
    },
  },
)

/** Short status label, e.g. Host, You, 4 / 10. A leading icon goes in as the first child. */
function Badge({
  className,
  variant = 'neutral',
  asChild = false,
  ...props
}: React.ComponentProps<'span'> & VariantProps<typeof badgeVariants> & { asChild?: boolean }) {
  const Comp = asChild ? Slot.Root : 'span'

  return (
    <Comp data-slot="badge" data-variant={variant} className={cn(badgeVariants({ variant }), className)} {...props} />
  )
}

export { Badge, badgeVariants }
