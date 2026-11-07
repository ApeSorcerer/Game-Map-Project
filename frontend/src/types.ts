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
  locationAccuracy: number;
  playersChooseTeams: boolean;
  teamSize: number;
  letPlayersJoinMidgame: boolean;
  allowPowerups: boolean;
  allowedPowerups: Record<Powerup, boolean>;
  UAV_cooldown_seconds: number;
  UAV_duration_seconds: number;
  UAV_radius_meters: number;
};

export type Powerup = 'UAV' | 'SeekAndDestroy' | 'StormBomb' | 'Lie';
export const POWERUP_LABELS: Record<Powerup, string> = {
  UAV: 'UAV', SeekAndDestroy: 'Seek and destroy', StormBomb: 'Storm bomb', Lie: 'Decoy location',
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
  locationAccuracy: 100,
  playersChooseTeams: true,
  teamSize: 0,
  letPlayersJoinMidgame: false,
  allowPowerups: false,
  allowedPowerups: { UAV: false, SeekAndDestroy: false, StormBomb: false, Lie: false },
  UAV_cooldown_seconds: 300,
  UAV_duration_seconds: 30,
  UAV_radius_meters: 250,
};

export const PLAYER_LIMIT_MIN = 1;
export const PLAYER_LIMIT_MAX = 50;
export const LOCATION_ACCURACY_MIN = 1;
export const LOCATION_ACCURACY_MAX = 500;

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
  | { type: 'JOIN_TEAM'; data: { teamId: number; playerId: number } }
  | { type: 'USE_POWERUP'; data: { powerupType: Powerup } }
  | { type: 'POWERUP_VISIBILITY_READY' }
  | { type: 'POWERUP_RESULT'; success: boolean; message?: string; powerUpType?: Powerup; durationSeconds?: number; waitingForVisibility?: boolean }
  | { type: 'POWERUP_ACTIVE'; powerUpType: Powerup; durationSeconds: number; cooldownSeconds: number }
  | { type: 'POWERUP_ENDED'; powerUpType: Powerup; cooldown: number }
  | { type: 'POWERUP_STATE'; powerUpType: Powerup; active: boolean; waitingForVisibility: boolean; activeSecondsRemaining: number; cooldownSecondsRemaining: number }
  | { type: 'LOCATION_REFRESH_REQUEST'; requesterId: number };

export type ConnectionStatus = 'connecting' | 'connected' | 'reconnecting' | 'disconnected';

export const roomSettings = (room: Room): GameSettings => room.settings ?? DEFAULT_SETTINGS;
