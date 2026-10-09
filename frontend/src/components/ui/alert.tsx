import { cva, type VariantProps } from 'class-variance-authority'
import type * as React from 'react'

import { cn } from '@/lib/utils'

// Spacing between title, description and action is margin rather than row gap: the icon spans
// three rows, and gaps around the empty ones would make a one-line alert taller.
const alertVariants = cva(
  'group/alert grid w-full grid-cols-[minmax(0,1fr)] items-start rounded-control border-2 px-3.5 py-3 text-left ' +
    'has-[>svg]:grid-cols-[auto_minmax(0,1fr)] has-[>svg]:gap-x-3 ' +
    '*:[svg]:row-span-3 *:[svg]:mt-0.5 *:[svg]:size-5 *:[svg]:shrink-0 *:[svg]:text-(--alert-accent)',
  {
    variants: {
      variant: {
        error: 'border-alarm bg-alarm-soft [--alert-accent:var(--color-alarm-strong)]',
        warning: 'border-caution bg-caution-soft [--alert-accent:var(--color-caution-strong)]',
        info: 'border-beacon bg-beacon-soft [--alert-accent:var(--color-beacon-strong)]',
        success: 'border-go bg-go-soft [--alert-accent:var(--color-go-strong)]',
      },
    },
    defaultVariants: {
      variant: 'error',
    },
  },
)

/**
 * Inline message block: an optional leading icon, then AlertTitle / AlertDescription / AlertAction.
 * Errors use role="alert" (announced immediately when mounted); other variants use role="status".
 * Mount it when the message appears rather than toggling visibility.
 */
function Alert({ className, variant = 'error', ...props }: React.ComponentProps<'div'> & VariantProps<typeof alertVariants>) {
  return (
    <div
      data-slot="alert"
      data-variant={variant}
      role={variant === 'error' ? 'alert' : 'status'}
      className={cn(alertVariants({ variant }), className)}
      {...props}
    />
  )
}

function AlertTitle({ className, ...props }: React.ComponentProps<'p'>) {
  return (
    <p
      data-slot="alert-title"
      className={cn('font-bold text-(--alert-accent) group-has-[>svg]/alert:col-start-2', className)}
      {...props}
    />
  )
}

/** Bold ink on its own; supporting text under a title. */
function AlertDescription({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="alert-description"
      className={cn(
        'text-base font-bold text-ink group-has-[>svg]/alert:col-start-2',
        '[[data-slot=alert-title]~&]:mt-0.5 [[data-slot=alert-title]~&]:font-normal [[data-slot=alert-title]~&]:text-ink-2',
        className,
      )}
      {...props}
    />
  )
}

/** e.g. a "Try again" button, under the text. */
function AlertAction({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="alert-action"
      className={cn('mt-2.5 flex flex-wrap gap-2 group-has-[>svg]/alert:col-start-2', className)}
      {...props}
    />
  )
}

export { Alert, AlertAction, AlertDescription, AlertTitle }
