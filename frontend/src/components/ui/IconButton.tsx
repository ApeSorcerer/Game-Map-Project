import type { ButtonHTMLAttributes, ReactNode, Ref } from 'react'
import { cn } from '../../lib/cn'

const variants = {
  /** Floating over the map: solid raised surface with a shadow. */
  float: 'bg-raised text-ink shadow-float enabled:hover:bg-sunken',
  /** Inside a panel. */
  plain: 'text-ink enabled:hover:bg-ink/8',
  outline: 'border-2 border-ink bg-surface text-ink enabled:hover:bg-sunken',
  primary: 'bg-flag text-flag-ink enabled:hover:bg-flag-hover',
} as const

const sizes = {
  md: 'size-12',
  lg: 'size-14',
} as const

export interface IconButtonProps extends Omit<ButtonHTMLAttributes<HTMLButtonElement>, 'children'> {
  /** Accessible name; also shown as the native tooltip. */
  label: string
  /** The icon, e.g. <CrosshairIcon />. */
  children: ReactNode
  variant?: keyof typeof variants
  size?: keyof typeof sizes
  ref?: Ref<HTMLButtonElement>
}

/** Square icon-only button with a 48px (or 56px) touch target. */
export function IconButton({
  label,
  variant = 'float',
  size = 'md',
  type = 'button',
  className,
  children,
  ...props
}: IconButtonProps) {
  return (
    <button
      type={type}
      aria-label={label}
      title={label}
      className={cn(
        'inline-flex shrink-0 items-center justify-center rounded-control',
        'transition-[transform,background-color] duration-150 ease-snap enabled:active:scale-[0.95]',
        'disabled:opacity-45',
        '[&_svg]:size-6',
        variants[variant],
        sizes[size],
        className,
      )}
      {...props}
    >
      {children}
    </button>
  )
}
