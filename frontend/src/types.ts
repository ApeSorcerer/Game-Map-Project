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
  SeekAndDestroy_cooldown_seconds: number;
  SeekAndDestroy_duration_seconds: number;
  teamPowerupSettings: Record<number, TeamPowerupSettings>;
  // storm: a safe zone that shrinks towards a small final zone, which then keeps moving
  stormEnabled: boolean;
  // how long the storm waits and how fast it closes; the server holds the timings behind each pace
  stormPace: StormPace;
  stormPhases: number;
  stormFinalRadiusMeters: number;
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
  stormFinalRadiusMeters: 75,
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
export const STORM_PHASES_MIN = 1;
export const STORM_PHASES_MAX = 8;
// input bounds, checked again by the server; the largest final radius depends on the play area (StormPreview)
export const STORM_FINAL_RADIUS_MIN = 30;

export type StormPace = 'RELAXED' | 'NORMAL' | 'FAST' | 'TEST';
export const STORM_PACE_LABELS: Record<StormPace, string> = { RELAXED: 'Relaxed', NORMAL: 'Normal', FAST: 'Fast', TEST: 'Test' };

// The server's estimate for the storm settings being edited (POST /storm/preview). A shrink's length depends
// on where each zone lands, which is only picked when the game starts, so the time to the final size is a range.
export type StormPacePreview = {
  pace: StormPace;
  firstShrinkSeconds: number;
  finalSizeFastestSeconds: number;
  finalSizeSlowestSeconds: number;
};
export type StormPreview = {
  finalRadiusMin: number;
  // the largest final radius this play area allows; below finalRadiusMin when it's too small for a storm
  finalRadiusMax: number;
  paces: StormPacePreview[];
};

// The server's verdict on our last reported position (STORM_STATUS). Safety is null when we're safe.
export type StormStatus = {
  inStorm: boolean;
  // outside the host's play area, not just outside the current zone
  outsidePlayArea: boolean;
  metersToSafety: number | null;
  // compass degrees towards the nearest safe ground
  bearing: number | null;
};

export type PlayerLocation = {
  playerId: number;
  lat: number;
  lng: number;
  accuracy: number;
  approximate?: boolean;
  // the sender was in the storm, so the server revealed their exact position to everyone
  inStorm?: boolean;
  receivedAt: number;
};

export type StormCircle = { center: GeoPoint; radiusMeters: number };

// GRACE, HOLD and MOVE_HOLD wait (from == to); SHRINK and MOVE animate from `from` to `to`
export type StormSegmentKind = 'GRACE' | 'SHRINK' | 'HOLD' | 'MOVE_HOLD' | 'MOVE';

export type StormSegment = {
  index: number;
  kind: StormSegmentKind;
  // epoch ms on the server's clock
  startsAt: number;
  endsAt: number;
  from: StormCircle;
  to: StormCircle;
};

export type StormState = {
  // the server's clock when it sent this, to correct for a phone clock that is off
  serverNow: number;
  segment: StormSegment;
  // the circle the zone is heading to (the one shown dashed during a wait)
  next: StormCircle;
  // shrinks completed or in progress; 0 during GRACE
  phase: number;
  totalPhases: number;
  // the final zone has started moving around (MOVE_HOLD / MOVE)
  moving: boolean;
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
  | { type: 'STORM_STATE'; data: StormState }
  | { type: 'STORM_STATUS'; data: StormStatus }
  | { type: 'CREATE_TEAM'; data: { name: string } }
  | { type: 'JOIN_TEAM'; data: { teamId: number; playerId: number } }
  | { type: 'USE_POWERUP'; data: { powerupType: Powerup; targetPlayerId?: number } }
  | { type: 'POWERUP_VISIBILITY_READY' }
  | { type: 'POWERUP_RESULT'; success: boolean; message?: string; powerUpType?: Powerup; durationSeconds?: number; waitingForVisibility?: boolean }
  | { type: 'POWERUP_ACTIVE'; powerUpType: Powerup; durationSeconds: number; cooldownSeconds: number }
  | { type: 'POWERUP_ENDED'; powerUpType: Powerup; cooldown: number; targetPlayerId?: number }
  | { type: 'POWERUP_STATE'; powerUpType: Powerup; active: boolean; waitingForVisibility: boolean; activeSecondsRemaining: number; cooldownSecondsRemaining: number; targetPlayerId?: number }
  | { type: 'LOCATION_REFRESH_REQUEST'; requesterId: number };

export type ConnectionStatus = 'connecting' | 'connected' | 'reconnecting' | 'disconnected';

export const roomSettings = (room: Room): GameSettings => room.settings ?? DEFAULT_SETTINGS;
