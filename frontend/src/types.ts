export type Player = {
  id: number;
  name: string;
};

export type LocationVisibility = 'EXACT' | 'VICINITY' | 'TEAM_ONLY' | 'NONE';

export const VISIBILITY_LABELS: Record<LocationVisibility, string> = {
  EXACT: 'Exact position',
  VICINITY: 'Approximate area (about 250 m)',
  TEAM_ONLY: 'Team only (teams are not available yet, so nobody is shown)',
  NONE: 'Each player can only see their own position'
};

export type GameSettings = {
  locationVisibility: LocationVisibility;
  playerLimit: number;
};

export type Room = {
  roomCode: string;
  host: Player;
  players: Player[];
  // the backend leaves this null until the host saves settings once
  settings: GameSettings | null;
};

// matches the backend's GameSettings field defaults
export const DEFAULT_SETTINGS: GameSettings = {
  locationVisibility: 'EXACT',
  playerLimit: 10,
};

export const PLAYER_LIMIT_MIN = 2;
export const PLAYER_LIMIT_MAX = 50;

export type PlayerLocation = {
  playerId: number;
  lat: number;
  lng: number;
  accuracy: number;
  // true when the sender blurred its position (VICINITY visibility)
  approximate: boolean;
  receivedAt: number;
};

// Messages on /game/{roomCode}/{playerId}. The backend sends LOBBY_UPDATE itself and
// relays anything a client sends to everyone in the room (including the sender).
export type SocketMessage =
  | { type: 'LOBBY_UPDATE'; data: Room }
  | { type: 'ROOM_CHANGED' }
  | { type: 'GAME_START'; from: number; settings: GameSettings }
  | { type: 'PLAYER_LOCATION'; data: Omit<PlayerLocation, 'receivedAt'> }
  | { type: 'PLAYER_LEFT'; playerId: number };

export type ConnectionStatus = 'connecting' | 'connected' | 'reconnecting' | 'disconnected';

export const roomSettings = (room: Room): GameSettings => room.settings ?? DEFAULT_SETTINGS;
