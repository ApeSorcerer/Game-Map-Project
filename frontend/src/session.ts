import type { Player } from './types';

// The backend stores players by id only, so the browser keeps its identity to survive reloads.
// Everything lives in localStorage so closing the tab (or the browser) doesn't lose it; the flip
// side is that all tabs of one browser are the same player.
export type StoredSession = {
  roomCode: string;
  player: Player;
  inGame: boolean;
  token?: string;
};

const KEY = 'game-map:session';
const DEVICE_KEY = 'game-map:device-id';

export function loadSession(): StoredSession | null {
  try {
    const raw = localStorage.getItem(KEY);
    if (!raw) return null;
    const value = JSON.parse(raw) as StoredSession;
    if (typeof value?.roomCode !== 'string' || typeof value?.player?.id !== 'number') return null;
    return value;
  } catch {
    return null;
  }
}

// storage can throw (e.g. blocked site data); the app still works, it just can't remember the room
export function saveSession(session: StoredSession) {
  try {
    localStorage.setItem(KEY, JSON.stringify(session));
  } catch {
    // ignore
  }
}

export function clearSession() {
  try {
    localStorage.removeItem(KEY);
  } catch {
    // ignore
  }
}

// This browser's player id, created once and reused for every room, so someone who closed the tab
// can rejoin as the same player. Browsers expose no hardware id; clearing site data makes a new one.
let fallbackDeviceId: number | null = null;
export function deviceId(): number {
  try {
    const stored = Number(localStorage.getItem(DEVICE_KEY));
    if (Number.isSafeInteger(stored) && stored > 0) return stored;
    const id = newPlayerId();
    localStorage.setItem(DEVICE_KEY, String(id));
    return id;
  } catch {
    fallbackDeviceId ??= newPlayerId();
    return fallbackDeviceId;
  }
}

/** Replaces a device ID when a legacy session cannot prove ownership of its old room identity. */
export function rotateDeviceId(): number {
  const id = newPlayerId();
  fallbackDeviceId = id;
  try {
    localStorage.setItem(DEVICE_KEY, String(id));
  } catch {
    // Keep the new ID in memory when storage is unavailable.
  }
  return id;
}

// Random 53-bit id: Date.now() collides when two people create or join in the same millisecond,
// and the id must stay within Number.MAX_SAFE_INTEGER to survive the round trip through Java's long.
export function newPlayerId(): number {
  const [high, low] = crypto.getRandomValues(new Uint32Array(2));
  return (high & 0x1fffff) * 2 ** 32 + low || 1;
}

export const ROOM_CODE_PATTERN = /^\d{6}$/;

export function roomCodeFromUrl(): string | null {
  const match = /^\/room\/(\d{6})\/?$/.exec(location.pathname);
  return match ? match[1] : null;
}

export function setUrlRoom(roomCode: string | null) {
  const path = roomCode ? `/room/${roomCode}` : '/';
  if (location.pathname !== path) history.replaceState(null, '', path);
}

export function roomLink(roomCode: string): string {
  return `${location.origin}/room/${roomCode}`;
}
