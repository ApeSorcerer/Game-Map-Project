import { hostToken, saveHostToken } from './hostSession';
import { type GamePreset, type GameSettings, type Player, type Room } from './types';

// which input an error is about, so the screen can show it on that field
export type ErrorField = 'name' | 'password' | 'code' | 'settings';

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
  readonly status: number | null;

  constructor(message: string, field: ErrorField | null = null, status: number | null = null) {
    super(message);
    this.field = field;
    this.status = status;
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
    throw new ApiError(message, null, response.status);
  }
  // Spring returns an empty 200 body when a controller returns null (e.g. unknown room code)
  const text = await response.text();
  return text ? (JSON.parse(text) as T) : null;
}

export function getRoom(roomCode: string): Promise<Room | null> {
  return request<Room>(`/rooms/${encodeURIComponent(roomCode)}`).then(room => room && normalizeRoom(room));
}

function hostAuth(): HeadersInit {
  const token = hostToken();
  return token ? { Authorization: `Bearer ${token}` } : {};
}

const MIN_PASSWORD_LENGTH = 8;
export const MAX_PASSWORD_LENGTH = 64;

export async function signInHost(username: string, password: string, newAccount: boolean): Promise<void> {
  if (!password) throw new ApiError('Enter your password.', 'password');
  if (newAccount && password.length < MIN_PASSWORD_LENGTH) {
    throw new ApiError(`Passwords need at least ${MIN_PASSWORD_LENGTH} characters.`, 'password');
  }
  let signedIn: { token: string } | null;
  try {
    signedIn = await request<{ token: string }>(newAccount ? '/api/hosts/register' : '/api/hosts/login', {
      method: 'POST',
      body: JSON.stringify({ username, password }),
    });
  } catch (error) {
    if (error instanceof ApiError && error.status === 409) throw new ApiError(error.message, 'name', 409);
    if (error instanceof ApiError && (error.status === 401 || error.status === 429)) {
      throw new ApiError(error.message, 'password', error.status);
    }
    throw error;
  }
  if (!signedIn) throw new ApiError('The server did not sign you in.');
  saveHostToken(signedIn.token);
}

export async function createRoom(hostName: string): Promise<Room> {
  const room = await request<Room>('/rooms', {
    method: 'POST',
    headers: hostAuth(),
    body: JSON.stringify({ name: hostName }),
  });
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

export async function getAvailablePresets(): Promise<GamePreset[]> {
  return (await request<GamePreset[]>('/api/presets', { headers: hostAuth() })) ?? [];
}

export async function createPreset(name: string, settings: GameSettings): Promise<GamePreset> {
  const preset = await request<GamePreset>('/api/presets', {
    method: 'POST',
    headers: hostAuth(),
    body: JSON.stringify({ name, settings }),
  });
  if (!preset) throw new ApiError('The server did not return the preset.');
  return preset;
}

export function errorMessage(error: unknown): string {
  return error instanceof ApiError ? error.message : 'Something went wrong. Please try again.';
}
