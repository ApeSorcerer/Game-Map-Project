import { type GamePreset, type GameSettings, type Player, type Room } from './types';

// which input an error is about, so the screen can show it on that field
export type ErrorField = 'name' | 'code' | 'settings';

// Older backend builds serialize RoomCode as { code: "123456" }.
export function normalizeRoom(room: Room): Room {
  const value: unknown = room.roomCode;
  const roomCode = typeof value === 'string'
    ? value
    : value && typeof value === 'object' && 'code' in value && typeof value.code === 'string'
      ? value.code
      : '';
  return { ...room, roomCode };
}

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

    let message = `The server rejected this request (${response.status}).`
    if (body) {
      try {
        const details = JSON.parse(body) as { message?: string; detail?: string };
        message = details.message ?? details.detail ?? message;
      } catch {
        //not JSON: backend controller sends plain text reasons for errors e.g., "Player area too small".
        if (response.status >= 400 && response.status < 500) message = body;
      }
    }
    throw new ApiError(message);
  }
  // Spring returns an empty 200 body when a controller returns null (e.g. unknown room code)
  const text = await response.text();
  return text ? (JSON.parse(text) as T) : null;
}

export function getRoom(roomCode: string): Promise<Room | null> {
  return request<Room>(`/rooms/${encodeURIComponent(roomCode)}`).then(room => room && normalizeRoom(room));
}

// The server signs the host in by name; their player id in the room is their account id (room.host.id).
export async function createRoom(hostName: string): Promise<Room> {
  const room = await request<Room>('/rooms', { method: 'POST', body: JSON.stringify({ name: hostName }) });
  if (!room) throw new ApiError('The server did not return a room.');
  return normalizeRoom(room);
}

// Resolves to the room and the player we are in it, which differs from `player` when rejoining.
export async function joinRoom(roomCode: string, player: Player): Promise<{ room: Room; player: Player }> {
  const room = await request<Room>(`/rooms/${encodeURIComponent(roomCode)}/join`, {
    method: 'POST',
    body: JSON.stringify(player),
  });
  if (!room) throw new ApiError('The server did not return the room.');
  const normalized = normalizeRoom(room);
  return { room: normalized, player: normalized.players.find(existing => existing.id === player.id) ?? player };
}

export async function updateSettings(roomCode: string, playerId: number, settings: GameSettings): Promise<Room> {
  const room = await request<Room>(`/rooms/${encodeURIComponent(roomCode)}/settings`, {
    method: 'PUT',
    body: JSON.stringify({ playerId, settings }),
  });
  if (!room) throw new ApiError('The server did not return the room.');
  return normalizeRoom(room);
}

// The built-in presets followed by the host's own saved ones.
export async function getAvailablePresets(hostId: number): Promise<GamePreset[]> {
  return (await request<GamePreset[]>(`/api/presets?hostId=${encodeURIComponent(hostId)}`)) ?? [];
}

// Saves the settings as a custom preset owned by the host.
export async function createPreset(hostId: number, name: string, settings: GameSettings): Promise<GamePreset> {
  const preset = await request<GamePreset>('/api/presets', {
    method: 'POST',
    body: JSON.stringify({ name, hostId, settings }),
  });
  if (!preset) throw new ApiError('The server did not return the preset.');
  return preset;
}

export function errorMessage(error: unknown): string {
  return error instanceof ApiError ? error.message : 'Something went wrong. Please try again.';
}
