import type { ButtonHTMLAttributes, MouseEvent, ReactNode, Ref } from 'react'
import { cn } from '../../lib/cn'
import { Spinner } from './Spinner'

const base =
  'relative inline-flex touch-manipulation select-none items-center justify-center gap-2 whitespace-nowrap rounded-control font-sans font-bold ' +
  'transition-[transform,background-color,border-color,color] duration-150 ease-snap enabled:active:scale-[0.97] ' +
  'disabled:opacity-45 aria-disabled:cursor-progress'

const variants = {
  /** The one thing to do on this screen. Ink on flag orange. */
  primary: 'bg-flag text-flag-ink shadow-[inset_0_-2px_0_rgb(0_0_0/0.16)] enabled:hover:bg-flag-hover',
  /** Alternatives to the primary action. Strong outline so it holds up in sunlight. */
  secondary: 'border-2 border-ink bg-surface text-ink enabled:hover:bg-sunken',
  /** Low-emphasis actions such as Back. */
  ghost: 'text-ink enabled:hover:bg-ink/8',
  /** Leaving or discarding. */
  danger: 'border-2 border-alarm bg-surface text-alarm-strong enabled:hover:bg-alarm-soft',
  /** Over the map: opaque raised surface with a shadow so it stays readable on any tile. */
  float: 'bg-raised text-ink shadow-float enabled:hover:bg-sunken',
} as const

const sizes = {
  sm: 'h-10 px-3.5 text-base',
  md: 'h-12 px-5 text-lg',
  lg: 'h-14 px-6 text-lg',
} as const

export type ButtonVariant = keyof typeof variants
export type ButtonSize = keyof typeof sizes

export interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant
  size?: ButtonSize
  /** Shows a spinner in place of the icon (keep or change the label yourself, e.g. "Saving…") and ignores clicks. */
  loading?: boolean
  /** Stretch to the container width (the default for stacked mobile actions). */
  block?: boolean
  /** Leading icon, e.g. <CopyIcon />. */
  icon?: ReactNode
  ref?: Ref<HTMLButtonElement>
}

export function Button({
  variant = 'primary',
  size = 'md',
  loading = false,
  block = false,
  icon,
  type = 'button',
  className,
  children,
  onClick,
  ...props
}: ButtonProps) {
  function handleClick(event: MouseEvent<HTMLButtonElement>) {
    // aria-disabled rather than disabled while loading, so keyboard focus isn't dropped
    if (loading) {
      event.preventDefault()
      return
    }
    onClick?.(event)
  }

  return (
    <button
      type={type}
      // a busy button stays fully opaque even when it is also disabled, so the spinner reads as progress
      className={cn(base, variants[variant], sizes[size], block && 'w-full', loading && 'disabled:opacity-100', className)}
      aria-busy={loading || undefined}
      aria-disabled={loading || undefined}
      onClick={handleClick}
      {...props}
    >
      {loading ? <Spinner size={size === 'sm' ? 'sm' : 'md'} /> : icon}
      {children}
    </button>
  )
}
