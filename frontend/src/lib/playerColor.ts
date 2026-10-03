// Map-symbol colours for other players. All pass 4.5:1 with white text and stay clear of
// flag orange (actions) and beacon blue (you), so a marker never reads as a button or as yourself.
export const PLAYER_COLORS = [
  '#b4236b', // magenta
  '#00796b', // teal
  '#5e35b1', // violet
  '#2e7d32', // forest
  '#8d4e1f', // contour brown
  '#455a64', // slate
  '#5b6e00', // olive
  '#8a6d00', // ochre
] as const

function hash(id: string | number): number {
  const key = String(id)
  let h = 0
  for (let i = 0; i < key.length; i++) h = (h * 31 + key.charCodeAt(i)) | 0
  return Math.abs(h)
}

/** A player's preferred colour, from their id alone (may collide with someone else's). */
export function playerColor(id: string | number): string {
  return PLAYER_COLORS[hash(id) % PLAYER_COLORS.length]
}

/**
 * Colours for everyone in a room, without repeats until the palette runs out. Players are
 * handled in room order (join order, the same on every device), each taking their preferred
 * colour or the next free one, so all players see the same colour for the same person.
 */
export function playerColors(players: readonly { id: number }[]): Record<number, string> {
  const colors: Record<number, string> = {}
  const taken = new Set<number>()
  for (const player of players) {
    let index = hash(player.id) % PLAYER_COLORS.length
    if (taken.size < PLAYER_COLORS.length) {
      while (taken.has(index)) index = (index + 1) % PLAYER_COLORS.length
    }
    taken.add(index)
    colors[player.id] = PLAYER_COLORS[index]
  }
  return colors
}

/** First visible character of a name, upper-cased, for avatars and markers. */
export function playerInitial(name: string): string {
  const first = Array.from(name.trim())[0]
  return first ? first.toLocaleUpperCase() : '?'
}
