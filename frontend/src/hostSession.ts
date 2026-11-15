// Sign-in tokens by host id. Keyed per host so a lobby always sends the token of the host who owns
// the room, even if another host account signed in on this browser since (e.g. in another tab).
const KEY = 'game-map:host-tokens';

// storage can throw (e.g. blocked site data); hosts then stay signed in only until the page closes
let fallback: Record<string, string> = {};

function readTokens(): Record<string, string> {
  try {
    const raw = localStorage.getItem(KEY);
    const parsed: unknown = raw ? JSON.parse(raw) : {};
    return parsed && typeof parsed === 'object' ? (parsed as Record<string, string>) : {};
  } catch {
    return fallback;
  }
}

function writeTokens(tokens: Record<string, string>) {
  fallback = tokens;
  try {
    localStorage.setItem(KEY, JSON.stringify(tokens));
  } catch {
    // ignore
  }
}

export function hostToken(hostId: number): string | null {
  const token = readTokens()[hostId];
  return typeof token === 'string' && token ? token : null;
}

export function saveHostToken(hostId: number, token: string) {
  writeTokens({ ...readTokens(), [hostId]: token });
}

export function forgetHostToken(hostId: number) {
  const tokens = { ...readTokens() };
  delete tokens[hostId];
  writeTokens(tokens);
}
