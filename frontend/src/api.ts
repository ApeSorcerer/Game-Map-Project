import { type GameBoundary, type GameSettings, type GeoPoint, type Player, type Room, type StormPreview } from './types';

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

export async function createRoom(host: Player): Promise<Room> {
  const room = await request<Room>('/rooms', { method: 'POST', body: JSON.stringify(host) });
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

// The server owns the play area rules and the storm's maths; the editor and the lobby ask it.
// Pass a signal to drop an answer that a newer edit has made stale.

/** What's wrong with a play area, in words for the host, or null when it can be saved. */
export async function checkPlayArea(boundary: GameBoundary, signal?: AbortSignal): Promise<string | null> {
  const result = await request<{ problem: string | null }>('/play-area/check', {
    method: 'POST',
    body: JSON.stringify(boundary),
    signal,
  });
  return result?.problem ?? null;
}

/** The play area outlined by a freehand stroke, and what's wrong with it if anything. */
export async function playAreaFromStroke(
  points: GeoPoint[],
  signal?: AbortSignal,
): Promise<{ boundary: GameBoundary | null; problem: string | null }> {
  const result = await request<{ boundary: GameBoundary | null; problem: string | null }>('/play-area/from-stroke', {
    method: 'POST',
    body: JSON.stringify({ points }),
    signal,
  });
  if (!result) throw new ApiError('The server did not return a shape.');
  return result;
}

/** How long each storm pace takes in this play area, and the largest final zone it allows. */
export async function previewStorm(
  boundary: GameBoundary,
  phases: number,
  finalRadiusMeters: number,
  signal?: AbortSignal,
): Promise<StormPreview> {
  const preview = await request<StormPreview>('/storm/preview', {
    method: 'POST',
    body: JSON.stringify({ boundary, phases, finalRadiusMeters }),
    signal,
  });
  if (!preview) throw new ApiError('The server did not return a storm estimate.');
  return preview;
}

export function errorMessage(error: unknown): string {
  return error instanceof ApiError ? error.message : 'Something went wrong. Please try again.';
}
