import { Avatar, AvatarFallback } from '@/components/ui/avatar'
import { playerColor, playerInitial } from '@/lib/playerColor'
import { cn } from '@/lib/utils'

export interface PlayerAvatarProps {
  name: string
  /** Seeds the colour when `color` isn't given. */
  id: string | number
  /** The player's map colour (see playerColors), so avatar and marker match. */
  color?: string
  /** Your own avatar is always beacon blue, like your dot on the map. */
  you?: boolean
  size?: 'sm' | 'default' | 'lg'
  className?: string
}

/** Initial on the player's map colour. Decorative: put the name next to it. */
export function PlayerAvatar({ name, id, color, you = false, size = 'default', className }: PlayerAvatarProps) {
  return (
    <Avatar aria-hidden="true" size={size} className={className}>
      <AvatarFallback
        style={you ? undefined : { backgroundColor: color ?? playerColor(id) }}
        className={cn('text-white', you && 'bg-beacon text-paper')}
      >
        {playerInitial(name)}
      </AvatarFallback>
    </Avatar>
  )
}
