// The token the server gave this browser when the host signed in. Host-only requests (creating a room,
// presets) send it; without it the server treats the request as not signed in. Kept in localStorage so a
// reload in the lobby still has the host's presets.
const KEY = 'game-map:host-token';

export function loadHostToken(): string | null {
  try {
    return localStorage.getItem(KEY);
  } catch {
    return null;
  }
}

// storage can throw (e.g. blocked site data); the host stays signed in until the page closes
let fallbackToken: string | null = null;

export function saveHostToken(token: string) {
  fallbackToken = token;
  try {
    localStorage.setItem(KEY, token);
  } catch {
    // ignore
  }
}

export function hostToken(): string | null {
  return loadHostToken() ?? fallbackToken;
}
