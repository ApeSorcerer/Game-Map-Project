import { roomSettings, type GameSettings, type Player, type Room } from './types';

// which input an error is about, so the screen can show it on that field
export type ErrorField = 'name' | 'code' | 'settings';

export class ApiError extends Error {
  readonly field: ErrorField | null;

  constructor(message: string, field: ErrorField | null = null) {
    super(message);
    this.field = field;
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T | null> {
  let response: Response;
  try {
    response = await fetch(path, {
      ...init,
      headers: { 'Content-Type': 'application/json', ...init?.headers },
    });
  } catch {
    throw new ApiError('Could not reach the server. Check your connection and try again.');
  }
  if (!response.ok) {
    const body = await response.text();
    // our controller sends a plain text reason for errors e.g., "Play area is too small".
    // checks it was request error, has body and isnt JSON.
    const isOurMessage = response.status >= 400 && response.status < 500 && body !== '' && !body.startsWith('{');
    throw new ApiError(isOurMessage ? body : `The server rejected the request ("{response.status}).`);
  }
  // Spring returns an empty 200 body when a controller returns null (e.g. unknown room code)
  const text = await response.text();
  return text ? (JSON.parse(text) as T) : null;
}

export function getRoom(roomCode: string): Promise<Room | null> {
  return request<Room>(`/rooms/${encodeURIComponent(roomCode)}`);
}

export async function createRoom(host: Player): Promise<Room> {
  const room = await request<Room>('/rooms', { method: 'POST', body: JSON.stringify(host) });
  if (!room) throw new ApiError('The server did not return a room.');
  return room;
}

// Resolves to the room and the player we are in it, which differs from `player` when rejoining.
export async function joinRoom(roomCode: string, player: Player): Promise<{ room: Room; player: Player }> {
  // The backend doesn't validate joins (unknown codes 500, limits and duplicate names are
  // not checked), so check what we can first. This is racy but good enough for a lobby.
  const existing = await getRoom(roomCode);
  if (!existing) throw new ApiError(`No room with code ${roomCode}.`, 'code');
  // Already in the room (e.g. the tab was closed): the backend has no leave, so we never left.
  // Joining again would list us twice, so just reconnect as the player we were.
  const already = existing.players.find(p => p.id === player.id);
  if (already) return { room: existing, player: already };
  if (existing.players.length >= roomSettings(existing).playerLimit) throw new ApiError('That room is full.');
  const name = player.name.trim().toLowerCase();
  if (existing.players.some(p => p.name.trim().toLowerCase() === name)) {
    throw new ApiError('Someone in that room already uses this name.', 'name');
  }

  const room = await request<Room>(`/rooms/${encodeURIComponent(roomCode)}/join`, {
    method: 'POST',
    body: JSON.stringify(player),
  });
  if (!room) throw new ApiError('The server did not return the room.');
  return { room, player };
}

export async function updateSettings(roomCode: string, playerId: number, settings: GameSettings): Promise<Room> {
  const room = await request<Room>(`/rooms/${encodeURIComponent(roomCode)}/settings`, {
    method: 'PUT',
    body: JSON.stringify({ playerId, settings }),
  });
  if (!room) throw new ApiError('The server did not return the room.');
  return room;
}

export function errorMessage(error: unknown): string {
  return error instanceof ApiError ? error.message : 'Something went wrong. Please try again.';
}
