export type Player = {
  id: number;
  name: string;
  teamId?: number;
};

export type Team = { id: number; name: string };

export type LocationVisibility = 'EXACT' | 'VICINITY' | 'TEAM_ONLY' | 'NONE';

//Where a player is relative to boundary.
export type BoundaryZone = 'SAFE' | 'NEAR_EDGE' | 'OUT';
// Players own boundary state.
export type BoundaryStatus = { zone: BoundaryZone; revealed: boolean };
// Boundary alert pop up.
export type OutOfBoundsAlert = { playerId: number; playerName: string };

export const VISIBILITY_LABELS: Record<LocationVisibility, string> = {
  EXACT: 'Exact position',
  VICINITY: 'Approximate area',
  TEAM_ONLY: 'Team-Based Visibility',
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
  teamVisibilityCustomized: boolean;
  teamVisibility: Record<string, number[]>;
  letPlayersJoinMidgame: boolean;
  allowPowerups: boolean;
  allowedPowerups: Record<Powerup, boolean>;
  UAV_cooldown_seconds: number;
  UAV_duration_seconds: number;
  SeekAndDestroy_cooldown_seconds: number;
  SeekAndDestroy_duration_seconds: number;
  teamPowerupSettings: Record<number, TeamPowerupSettings>;
  stormEnabled: boolean;
  stormPace: StormPace;
  stormPhases: number;
  stormFinalRadiusMeters: number;
};

export type StormPace = 'RELAXED' | 'NORMAL' | 'FAST' | 'TEST';

// same values as StormPace.java
export const STORM_PACES: Record<StormPace, { label: string; graceSeconds: number; holdSeconds: number; shrinkSeconds: number }> = {
  RELAXED: { label: 'Relaxed', graceSeconds: 600, holdSeconds: 300, shrinkSeconds: 240 },
  NORMAL: { label: 'Normal', graceSeconds: 300, holdSeconds: 180, shrinkSeconds: 120 },
  FAST: { label: 'Fast', graceSeconds: 120, holdSeconds: 90, shrinkSeconds: 60 },
  TEST: { label: 'Test', graceSeconds: 10, holdSeconds: 10, shrinkSeconds: 10 },
};

export type StormZone = { center: GeoPoint; radiusMeters: number };

export type StormPlan = {
  startedAt: number;
  graceMillis: number;
  holdMillis: number;
  shrinkMillis: number;
  zones: StormZone[];
};


export type TeamPowerupSettings = {
  allowedPowerups: Record<Powerup, boolean>;
  UAV_cooldown_seconds: number;
  UAV_duration_seconds: number;
  SeekAndDestroy_cooldown_seconds: number;
  SeekAndDestroy_duration_seconds: number;
};

export type Powerup = 'UAV' | 'SeekAndDestroy';
export type GameStatus = 'LOBBY' | 'IN_PROGRESS' | 'FINISHED';

export const POWERUP_LABELS: Record<Powerup, string> = {
  UAV: 'UAV', SeekAndDestroy: 'Seek and destroy',
};

export type GamePreset = {
  id: number;
  name: string;
  /** The owning host's id (their player id as host); null for built-in presets. */
  hostId: number | null;
  settings: GameSettings;
};

export type Room = {
  roomCode: string;
  host: Player;
  players: Player[];
  settings: GameSettings | null;
  status: GameStatus;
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
  teamVisibilityCustomized: false,
  teamVisibility: {},
  letPlayersJoinMidgame: false,
  allowPowerups: false,
  allowedPowerups: { UAV: false, SeekAndDestroy: false },
  UAV_cooldown_seconds: 300,
  UAV_duration_seconds: 30,
  SeekAndDestroy_cooldown_seconds: 300,
  SeekAndDestroy_duration_seconds: 30,
  teamPowerupSettings: {},
  stormEnabled: false,
  stormPace: 'NORMAL',
  stormPhases: 4,
  stormFinalRadiusMeters: 50,
};

export function isPowerupAllowedForTeam(settings: GameSettings, teamId: number | undefined, powerup: Powerup): boolean {
  if (!settings.allowPowerups || !settings.allowedPowerups[powerup]) return false;
  const teamSettings = settings.teamPowerupSettings ?? {};
  const teamConfig = teamId !== undefined && teamId > 0 ? teamSettings[teamId] : undefined;
  if (!teamConfig) return true;
  return teamConfig.allowedPowerups?.[powerup] ?? true;
}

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
  | { type: 'END_GAME' }
  | { type: 'GAME_END'; data?: Room | null }
  | { type: 'GAME_END_RESULT'; success: boolean; message?: string }
  | { type: 'GAME_ACTION_RESULT'; success: boolean; message?: string }
  | { type: 'PLAYER_LOCATION'; data: Omit<PlayerLocation, 'receivedAt'> }
  | { type: 'PLAYER_LEFT'; playerId: number }
  | { type: 'PLAYER_DISCONNECTED' | 'HOST_DISCONNECTED'; message: string }
  | { type: 'PLAYER_RECONNECTED' | 'HOST_LEFT'; playerId: number }
  | { type: 'ERROR'; success: false; message: string }
  | { type: 'CREATE_TEAM'; data: { name: string } }
  | { type: 'JOIN_TEAM'; data: { teamId: number; playerId: number } }
  | { type: 'USE_POWERUP'; data: { powerupType: Powerup; targetPlayerId?: number } }
  | { type: 'POWERUP_VISIBILITY_READY' }
  | { type: 'POWERUP_RESULT'; success: boolean; message?: string; powerUpType?: Powerup; durationSeconds?: number; waitingForVisibility?: boolean }
  | { type: 'POWERUP_ACTIVE'; powerUpType: Powerup; durationSeconds: number; cooldownSeconds: number }
  | { type: 'POWERUP_ENDED'; powerUpType: Powerup; cooldown: number; targetPlayerId?: number }
  | { type: 'POWERUP_STATE'; powerUpType: Powerup; active: boolean; waitingForVisibility: boolean; activeSecondsRemaining: number; cooldownSecondsRemaining: number; targetPlayerId?: number }
  | { type: 'LOCATION_REFRESH_REQUEST'; requesterId: number }
  | { type: 'BOUNDARY_STATUS'; zone: BoundaryZone; revealed: boolean }
  | {type : 'PLAYER_OUT_OF_BOUNDS'; playerId: number; playerName: string }
  | { type: 'PLAYER_HIDDEN'; playerId: number }
  | { type: 'STORM_PLAN'; data: StormPlan & { serverTime: number } };

export type ConnectionStatus = 'connecting' | 'connected' | 'reconnecting' | 'disconnected';

export const roomSettings = (room: Room): GameSettings => room.settings ?? DEFAULT_SETTINGS;
