import { useId, type HTMLAttributes, type ReactNode } from 'react'
import { cn } from '../../lib/cn'
import { eyebrowClass } from './styles'

const variants = {
  /** Content block on the page */
  card: 'bg-surface shadow-lift',
  /** HUD over the map: opaque, floats on a shadow so it stays readable over tiles */
  float: 'bg-raised shadow-float',
  /** Grouping inside a card */
  inset: 'bg-sunken',
} as const

const paddings = {
  none: '',
  sm: 'p-3',
  md: 'p-4 sm:p-5',
  lg: 'p-5 sm:p-6',
} as const

export interface PanelProps extends Omit<HTMLAttributes<HTMLElement>, 'title'> {
  as?: 'section' | 'div' | 'aside' | 'header' | 'form'
  variant?: keyof typeof variants
  padding?: keyof typeof paddings
  /** Small map-legend label above the title */
  eyebrow?: ReactNode
  title?: ReactNode
  headingLevel?: 2 | 3
  /** Right side of the header row, e.g. a Badge or IconButton */
  actions?: ReactNode
}

export function Panel({
  as: Tag = 'section',
  variant = 'card',
  padding = 'md',
  eyebrow,
  title,
  headingLevel = 2,
  actions,
  className,
  children,
  ...props
}: PanelProps) {
  const titleId = useId()
  const Heading = headingLevel === 2 ? 'h2' : 'h3'
  const hasHeader = Boolean(eyebrow || title || actions)

  return (
    <Tag
      // only landmark-ish elements take a label; a plain div can't be named
      aria-labelledby={title && Tag !== 'div' && Tag !== 'header' ? titleId : undefined}
      className={cn('flex flex-col gap-4 rounded-card', variants[variant], paddings[padding], className)}
      {...props}
    >
      {hasHeader && (
        <div className="flex items-start justify-between gap-3">
          <div className="flex min-w-0 flex-col gap-1">
            {eyebrow && <p className={eyebrowClass}>{eyebrow}</p>}
            {title && (
              <Heading
                id={titleId}
                className="font-display text-xl leading-tight font-extrabold tracking-[-0.01em] font-stretch-semi-expanded text-ink"
              >
                {title}
              </Heading>
            )}
          </div>
          {actions && <div className="flex shrink-0 items-center gap-2">{actions}</div>}
        </div>
      )}
      {children}
    </Tag>
  )
}
