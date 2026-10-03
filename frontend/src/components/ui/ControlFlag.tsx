import { cn } from '../../lib/cn'

export interface ControlFlagProps {
  className?: string
  /** Accessible name; omit when the flag is decorative. */
  title?: string
}

/**
 * The orienteering control flag: a square split corner to corner, white over orange.
 * The project's mark (favicon, wordmark, host badge, room-code card).
 */
export function ControlFlag({ className, title }: ControlFlagProps) {
  return (
    <svg
      viewBox="0 0 24 24"
      role={title ? 'img' : undefined}
      aria-label={title}
      aria-hidden={title ? undefined : true}
      focusable="false"
      className={cn('size-6 shrink-0 text-ink', className)}
    >
      <rect x="1" y="1" width="22" height="22" rx="2" fill="#fff" />
      <path d="M23 1v20a2 2 0 0 1-2 2H1Z" fill="var(--color-flag)" />
      <rect x="1" y="1" width="22" height="22" rx="2" fill="none" stroke="currentColor" strokeWidth="2" />
    </svg>
  )
}

export interface WordmarkProps {
  size?: 'md' | 'lg'
  className?: string
}

/** Flag plus "Game Map" set wide, like a trail sign. */
export function Wordmark({ size = 'md', className }: WordmarkProps) {
  return (
    <span className={cn('inline-flex items-center', size === 'lg' ? 'gap-3' : 'gap-2.5', className)}>
      <ControlFlag className={size === 'lg' ? 'size-9' : 'size-7'} />
      <span
        className={cn(
          'font-display leading-none font-black tracking-[0.04em] font-stretch-125% text-ink uppercase',
          size === 'lg' ? 'text-3xl' : 'text-xl',
        )}
      >
        Game Map
      </span>
    </span>
  )
}
