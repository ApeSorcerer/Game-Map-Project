import { cva, type VariantProps } from 'class-variance-authority'
import { Slot } from 'radix-ui'
import type * as React from 'react'

import { Spinner } from '@/components/ui/spinner'
import { cn } from '@/lib/utils'

const buttonVariants = cva(
  'relative inline-flex shrink-0 touch-manipulation items-center justify-center gap-2 rounded-control font-sans font-bold whitespace-nowrap select-none ' +
    'transition-[transform,background-color,border-color,color] duration-150 ease-snap enabled:active:scale-[0.97] ' +
    'disabled:opacity-45 aria-disabled:cursor-progress [&_svg]:pointer-events-none [&_svg]:shrink-0',
  {
    variants: {
      variant: {
        /** The one thing to do on this screen. Ink on flag orange. */
        default: 'bg-flag text-flag-ink shadow-[inset_0_-2px_0_rgb(0_0_0/0.16)] enabled:hover:bg-flag-hover',
        /** Alternatives to the primary action. Strong outline so it holds up in sunlight. */
        secondary: 'border-2 border-ink bg-surface text-ink enabled:hover:bg-sunken',
        /** Same as secondary; the name shadcn registry components use. */
        outline: 'border-2 border-ink bg-surface text-ink enabled:hover:bg-sunken',
        /** Low-emphasis actions such as Back. */
        ghost: 'text-ink enabled:hover:bg-ink/8',
        /** Leaving or discarding. */
        destructive: 'border-2 border-alarm bg-surface text-alarm-strong enabled:hover:bg-alarm-soft',
        /** Over the map: opaque raised surface with a shadow so it stays readable on any tile. */
        float: 'bg-raised text-ink shadow-float enabled:hover:bg-sunken',
        link: 'text-ink underline-offset-4 enabled:hover:underline',
      },
      size: {
        sm: 'h-10 px-3.5 text-base',
        default: 'h-12 px-5 text-lg',
        lg: 'h-14 px-6 text-lg',
        /** Icon-only sizes keep a 40 / 48 / 56px touch target; give the button an aria-label. */
        'icon-sm': 'size-10 enabled:active:scale-[0.95] [&_svg]:size-5',
        icon: 'size-12 enabled:active:scale-[0.95] [&_svg]:size-6',
        'icon-lg': 'size-14 enabled:active:scale-[0.95] [&_svg]:size-6',
      },
    },
    defaultVariants: {
      variant: 'default',
      size: 'default',
    },
  },
)

function Button({
  className,
  variant = 'default',
  size = 'default',
  asChild = false,
  loading = false,
  type,
  onClick,
  children,
  ...props
}: React.ComponentProps<'button'> &
  VariantProps<typeof buttonVariants> & {
    asChild?: boolean
    /**
     * Shows a spinner before the label (change the label yourself, e.g. "Saving…") and ignores clicks.
     * Ignored with `asChild`: Slot runs the child's own click handler first, so it couldn't be blocked.
     */
    loading?: boolean
  }) {
  const Comp = asChild ? Slot.Root : 'button'
  const busy = loading && !asChild

  return (
    <Comp
      data-slot="button"
      data-variant={variant}
      data-size={size}
      // a plain button by default, so one inside a form never submits it by accident
      type={asChild ? type : (type ?? 'button')}
      // a busy button stays fully opaque even when it is also disabled, so the spinner reads as progress
      className={cn(buttonVariants({ variant, size }), busy && 'disabled:opacity-100', className)}
      // aria-disabled rather than disabled while loading, so keyboard focus isn't dropped
      aria-busy={busy || undefined}
      aria-disabled={busy || undefined}
      onClick={busy ? (event: React.MouseEvent<HTMLButtonElement>) => event.preventDefault() : onClick}
      {...props}
    >
      {asChild ? (
        children
      ) : (
        <>
          {busy && <Spinner size={size === 'sm' || size === 'icon-sm' ? 'sm' : 'md'} />}
          {children}
        </>
      )}
    </Comp>
  )
}

export { Button, buttonVariants }
