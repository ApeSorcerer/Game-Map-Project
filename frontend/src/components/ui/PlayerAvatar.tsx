import { cn } from '../../lib/cn'
import { playerColor, playerInitial } from '../../lib/playerColor'

const sizes = {
  sm: 'size-7 text-sm',
  md: 'size-9 text-base',
  lg: 'size-12 text-xl',
} as const

export interface PlayerAvatarProps {
  name: string
  /** Seeds the colour when `color` isn't given. */
  id: string | number
  /** The player's map colour (see playerColors), so avatar and marker match. */
  color?: string
  /** Your own avatar is always beacon blue, like your dot on the map. */
  you?: boolean
  size?: keyof typeof sizes
  className?: string
}

/** Initial on the player's map colour. Decorative: put the name next to it. */
export function PlayerAvatar({ name, id, color, you = false, size = 'md', className }: PlayerAvatarProps) {
  return (
    <span
      aria-hidden="true"
      style={you ? undefined : { backgroundColor: color ?? playerColor(id) }}
      className={cn(
        'inline-flex shrink-0 items-center justify-center rounded-full font-display leading-none font-extrabold font-stretch-semi-expanded text-white select-none',
        you && 'bg-beacon text-paper',
        sizes[size],
        className,
      )}
    >
      {playerInitial(name)}
    </span>
  )
}
