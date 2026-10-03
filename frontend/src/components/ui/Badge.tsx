import type { HTMLAttributes, ReactNode } from 'react'
import { cn } from '../../lib/cn'

const tones = {
  neutral: 'bg-sunken text-ink-2 shadow-[inset_0_0_0_1px_var(--color-rule)]',
  /** Host */
  flag: 'bg-flag-soft text-flag-strong',
  /** You */
  beacon: 'bg-beacon-soft text-beacon-strong',
  go: 'bg-go-soft text-go-strong',
  caution: 'bg-caution-soft text-caution-strong',
  alarm: 'bg-alarm-soft text-alarm-strong',
} as const

export type BadgeTone = keyof typeof tones

export interface BadgeProps extends HTMLAttributes<HTMLSpanElement> {
  tone?: BadgeTone
  icon?: ReactNode
}

/** Short status label, e.g. Host, You, 4 / 10. */
export function Badge({ tone = 'neutral', icon, className, children, ...props }: BadgeProps) {
  return (
    <span
      className={cn(
        'inline-flex h-6 items-center gap-1 rounded-[0.3125rem] px-2 text-sm leading-none font-bold whitespace-nowrap [&_svg]:size-3.5',
        tones[tone],
        className,
      )}
      {...props}
    >
      {icon}
      {children}
    </span>
  )
}
