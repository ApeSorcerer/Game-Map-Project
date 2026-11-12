import { type GameSettings, type Room } from './types';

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
export type RoomSessionResponse = {
  room: Room;
  playerId: number;
  token: string;
};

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

export async function createRoom(host: { name: string}): Promise<RoomSessionResponse> {
  const response = await request<RoomSessionResponse>('/rooms',{
    method: 'POST',
    body: JSON.stringify({ name: host.name}),
  })
  if (!response){
    throw new ApiError("The server did not return a room")
  }
  return {
    ...response,
    room: normalizeRoom(response.room),
  };
}

// Resolves to the room and the player we are in it, which differs from `player` when rejoining.
export async function joinRoom(roomCode: string, player: { name: string }): Promise<RoomSessionResponse> {
  const response = await request<RoomSessionResponse>(`/rooms/${encodeURIComponent(roomCode)}/join`,{
    method: 'POST', body: JSON.stringify({ name: player.name}),
  });
  if (!response) {
    throw new ApiError('The server did not return the room.');
  }
  return {
    ...response,
    room: normalizeRoom(response.room),
  };
}

export async function updateSettings(roomCode: string,token: string, settings: GameSettings): Promise<Room> {
  const room = await request<Room>(`/rooms/${encodeURIComponent(roomCode)}/settings`, {
    method: 'PUT',
    headers: {Authorization:  `Bearer ${token}`,
    },
    body: JSON.stringify({ settings }),
  });
  if (!room) throw new ApiError('The server did not return the room.');
  return normalizeRoom(room);
}

export function errorMessage(error: unknown): string {
  return error instanceof ApiError ? error.message : 'Something went wrong. Please try again.';
}
