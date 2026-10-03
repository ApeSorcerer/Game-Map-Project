import type { ReactNode } from 'react'
import { cn } from '../../lib/cn'
import { AlertIcon, CheckCircleIcon, InfoIcon } from './icons'

const tones = {
  error: { box: 'border-alarm bg-alarm-soft', accent: 'text-alarm-strong', Icon: AlertIcon },
  warning: { box: 'border-caution bg-caution-soft', accent: 'text-caution-strong', Icon: AlertIcon },
  info: { box: 'border-beacon bg-beacon-soft', accent: 'text-beacon-strong', Icon: InfoIcon },
  success: { box: 'border-go bg-go-soft', accent: 'text-go-strong', Icon: CheckCircleIcon },
} as const

export type AlertTone = keyof typeof tones

export interface AlertProps {
  tone?: AlertTone
  title?: ReactNode
  children?: ReactNode
  /** e.g. a "Try again" button */
  action?: ReactNode
  className?: string
}

/**
 * Inline message block. Errors use role="alert" (announced immediately when mounted);
 * other tones use role="status". Mount it when the message appears rather than toggling visibility.
 */
export function Alert({ tone = 'error', title, children, action, className }: AlertProps) {
  const { box, accent, Icon } = tones[tone]
  return (
    <div
      role={tone === 'error' ? 'alert' : 'status'}
      className={cn('flex items-start gap-3 rounded-control border-2 px-3.5 py-3', box, className)}
    >
      <Icon className={cn('mt-0.5 size-5 shrink-0', accent)} />
      <div className="flex min-w-0 flex-1 flex-col gap-0.5">
        {title && <p className={cn('font-bold', accent)}>{title}</p>}
        {children && <div className={cn('text-base', title ? 'text-ink-2' : 'font-bold text-ink')}>{children}</div>}
        {action && <div className="mt-2 flex flex-wrap gap-2">{action}</div>}
      </div>
    </div>
  )
}
