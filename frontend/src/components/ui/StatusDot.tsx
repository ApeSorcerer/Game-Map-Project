import { cn } from '../../lib/cn'

const tones = {
  go: 'bg-go',
  caution: 'bg-caution',
  alarm: 'bg-alarm',
  beacon: 'bg-beacon',
  idle: 'bg-ink-4',
} as const

export type StatusTone = keyof typeof tones

export interface StatusDotProps {
  tone?: StatusTone
  /** Radiating ring for in-progress states. Stops under prefers-reduced-motion. */
  pulse?: boolean
  size?: 'sm' | 'md'
  /** Screen-reader text; omit when a visible label sits next to the dot. */
  label?: string
  className?: string
}

export function StatusDot({ tone = 'idle', pulse = false, size = 'md', label, className }: StatusDotProps) {
  return (
    <span className={cn('relative inline-flex shrink-0', size === 'sm' ? 'size-2' : 'size-2.5', className)}>
      {pulse && <span aria-hidden="true" className={cn('absolute inset-0 animate-beacon rounded-full', tones[tone])} />}
      <span aria-hidden="true" className={cn('relative size-full rounded-full', tones[tone])} />
      {label && <span className="sr-only">{label}</span>}
    </span>
  )
}

export type ConnectionState = 'connecting' | 'connected' | 'reconnecting' | 'disconnected'

const connection: Record<ConnectionState, { tone: StatusTone; pulse: boolean; text: string }> = {
  connecting: { tone: 'caution', pulse: true, text: 'Connecting…' },
  // lowercase on purpose: the status reads as a sentence
  connected: { tone: 'go', pulse: false, text: "You're connected" },
  reconnecting: { tone: 'caution', pulse: true, text: 'Reconnecting…' },
  disconnected: { tone: 'alarm', pulse: false, text: 'Disconnected' },
}

export interface ConnectionStatusProps {
  status: ConnectionState
  /** Dot only, with the text kept for screen readers (for tight HUD spots). `'mobile'`: dot only below md. */
  compact?: boolean | 'mobile'
  className?: string
}

/** Live-game connection indicator; changes are announced politely. */
export function ConnectionStatus({ status, compact = false, className }: ConnectionStatusProps) {
  const { tone, pulse, text } = connection[status]
  return (
    <span role="status" className={cn('inline-flex items-center gap-2 text-sm font-bold text-ink-2', className)}>
      <StatusDot tone={tone} pulse={pulse} />
      <span className={compact === 'mobile' ? 'sr-only md:not-sr-only' : compact ? 'sr-only' : undefined}>{text}</span>
    </span>
  )
}
