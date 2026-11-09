import type { Player } from './types';

// The backend stores players by id only, so the browser keeps its identity to survive reloads.
// Everything lives in localStorage so closing the tab (or the browser) doesn't lose it; the flip
// side is that all tabs of one browser are the same player.
export type StoredSession = {
  roomCode: string;
  player: Player;
  inGame: boolean;
  token: string;
};

const KEY = 'game-map:session';

export function loadSession(): StoredSession | null {
  try {
    const raw = localStorage.getItem(KEY);
    if (!raw) return null;
    const value = JSON.parse(raw) as StoredSession;

    if (
        typeof value?.roomCode !== 'string' ||
        typeof value?.player?.id !== 'number' ||
        typeof value?.token !== 'string' ||
        !value.token
    ){
    return null;
    }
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
