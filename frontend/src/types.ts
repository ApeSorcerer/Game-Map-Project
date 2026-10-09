export type Player = {
  id: number;
  name: string;
  teamId?: number;
};

export type Team = { id: number; name: string };

export type LocationVisibility = 'EXACT' | 'VICINITY' | 'TEAM_ONLY' | 'NONE';

export const VISIBILITY_LABELS: Record<LocationVisibility, string> = {
  EXACT: 'Exact position',
  VICINITY: 'Approximate area (about 250 m)',
  TEAM_ONLY: 'Team only (players see teammates)',
  NONE: 'Each player can only see their own position'
};

export type GeoPoint = { lat: number; lng: number };
// Circle or Polygon
export type GameBoundary =
  | { type: 'CIRCLE'; center: GeoPoint; radiusMeters: number }
  | { type: 'POLYGON'; points: GeoPoint[] };

export type GameSettings = {
  locationVisibility: LocationVisibility;
  playerLimit: number;
  boundary: GameBoundary | null;
};

export type Room = {
  roomCode: string;
  host: Player;
  players: Player[];
  settings: GameSettings | null;
  started?: boolean;
  teams?: Record<string, Team>;
};

// matches the backend's GameSettings field defaults
export const DEFAULT_SETTINGS: GameSettings = {
  locationVisibility: 'EXACT',
  playerLimit: 10,
  boundary: null,
};

export const PLAYER_LIMIT_MIN = 2;
export const PLAYER_LIMIT_MAX = 50;

export type PlayerLocation = {
  playerId: number;
  lat: number;
  lng: number;
  accuracy: number;
  approximate?: boolean;
  receivedAt: number;
};


export type SocketMessage =
  | { type: 'LOBBY_UPDATE'; data: Room }
  | { type: 'GAME_START'; from: number; settings: GameSettings }
  | { type: 'PLAYER_LOCATION'; data: Omit<PlayerLocation, 'receivedAt'> }
  | { type: 'PLAYER_LEFT'; playerId: number }
  | { type: 'CREATE_TEAM'; data: { name: string } }
  | { type: 'JOIN_TEAM'; data: { teamId: number; playerId: number } };

export type ConnectionStatus = 'connecting' | 'connected' | 'reconnecting' | 'disconnected';

export const roomSettings = (room: Room): GameSettings => room.settings ?? DEFAULT_SETTINGS;
