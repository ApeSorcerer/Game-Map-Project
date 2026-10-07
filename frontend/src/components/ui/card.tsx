import { cva, type VariantProps } from 'class-variance-authority'
import { Slot } from 'radix-ui'
import type * as React from 'react'

import { cn } from '@/lib/utils'

const cardVariants = cva('group/card flex flex-col gap-4 rounded-card text-ink', {
  variants: {
    variant: {
      /** Content block on the page */
      card: 'bg-surface shadow-lift',
      /** HUD over the map: opaque, floats on a shadow so it stays readable over tiles */
      float: 'bg-raised shadow-float',
      /** Grouping inside a card */
      inset: 'bg-sunken',
    },
    size: {
      none: '',
      sm: 'p-3',
      default: 'p-4 sm:p-5',
      lg: 'p-5 sm:p-6',
    },
  },
  defaultVariants: {
    variant: 'card',
    size: 'default',
  },
})

/**
 * Card container. Render a landmark with `asChild` (e.g. <Card asChild><section aria-labelledby=…>),
 * and give its CardTitle the matching id.
 */
function Card({
  className,
  variant = 'card',
  size = 'default',
  asChild = false,
  ...props
}: React.ComponentProps<'div'> & VariantProps<typeof cardVariants> & { asChild?: boolean }) {
  const Comp = asChild ? Slot.Root : 'div'

  return (
    <Comp
      data-slot="card"
      data-variant={variant}
      data-size={size}
      className={cn(cardVariants({ variant, size }), className)}
      {...props}
    />
  )
}

/** Eyebrow and title on the left, CardAction on the right. Gaps are margins (see CardAction). */
function CardHeader({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="card-header"
      className={cn(
        'grid auto-rows-min grid-cols-[minmax(0,1fr)] items-start has-data-[slot=card-action]:grid-cols-[minmax(0,1fr)_auto] has-data-[slot=card-action]:gap-x-3',
        className,
      )}
      {...props}
    />
  )
}

/** Small map-legend label above the title. */
function CardEyebrow({ className, ...props }: React.ComponentProps<'p'>) {
  return (
    <p
      data-slot="card-eyebrow"
      className={cn(
        'font-display text-xs font-bold tracking-[0.14em] font-stretch-125% text-ink-3 uppercase',
        className,
      )}
      {...props}
    />
  )
}

/** Renders a div; use `asChild` with an h2 / h3 for a real heading. */
function CardTitle({ className, asChild = false, ...props }: React.ComponentProps<'div'> & { asChild?: boolean }) {
  const Comp = asChild ? Slot.Root : 'div'

  return (
    <Comp
      data-slot="card-title"
      className={cn(
        'font-display text-xl leading-tight font-extrabold tracking-[-0.01em] font-stretch-semi-expanded text-ink [[data-slot=card-eyebrow]~&]:mt-1',
        className,
      )}
      {...props}
    />
  )
}

function CardDescription({ className, ...props }: React.ComponentProps<'p'>) {
  return (
    <p
      data-slot="card-description"
      className={cn('text-sm text-ink-3 [[data-slot=card-title]~&]:mt-1', className)}
      {...props}
    />
  )
}

// spans the header's rows; with margins instead of row gaps, an unused row adds no height
function CardAction({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="card-action"
      className={cn('col-start-2 row-span-3 row-start-1 flex items-center gap-2 self-start justify-self-end', className)}
      {...props}
    />
  )
}

function CardContent({ className, ...props }: React.ComponentProps<'div'>) {
  return <div data-slot="card-content" className={cn('flex flex-col gap-4', className)} {...props} />
}

function CardFooter({ className, ...props }: React.ComponentProps<'div'>) {
  return <div data-slot="card-footer" className={cn('flex items-center gap-2', className)} {...props} />
}

export { Card, CardAction, CardContent, CardDescription, CardEyebrow, CardFooter, CardHeader, CardTitle }
