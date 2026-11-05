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
  // storm: a safe zone that shrinks towards a small final zone, which then keeps moving
  stormEnabled: boolean;
  stormPhases: number;
  stormGraceSeconds: number;
  stormHoldSeconds: number;
  stormShrinkSeconds: number;
  stormMovePauseSeconds: number;
  stormSpeedMps: number;
  stormFinalRadiusMeters: number;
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
  stormEnabled: false,
  stormPhases: 4,
  stormGraceSeconds: 300,
  stormHoldSeconds: 180,
  stormShrinkSeconds: 120,
  stormMovePauseSeconds: 120,
  stormSpeedMps: 1,
  stormFinalRadiusMeters: 75,
};

export const PLAYER_LIMIT_MIN = 1;
export const PLAYER_LIMIT_MAX = 50;
export const LOCATION_ACCURACY_MIN = 1;
export const LOCATION_ACCURACY_MAX = 500;
export const STORM_PHASES_MIN = 1;
export const STORM_PHASES_MAX = 8;
// the server also caps the final radius at 0.9 × the largest circle that fits the play area
export const STORM_FINAL_RADIUS_MIN = 30;
export const STORM_FINAL_RADIUS_MAX = 2000;

// the storm settings a pace sets in one go
export type StormTiming = Pick<
  GameSettings,
  'stormGraceSeconds' | 'stormHoldSeconds' | 'stormShrinkSeconds' | 'stormMovePauseSeconds' | 'stormSpeedMps'
>;
export type StormPace = 'RELAXED' | 'NORMAL' | 'FAST' | 'TEST';
// Normal matches the defaults; Test runs the whole storm in a couple of minutes for trying it out
export const STORM_PACES: Record<StormPace, { label: string; timing: StormTiming }> = {
  RELAXED: { label: 'Relaxed', timing: { stormGraceSeconds: 600, stormHoldSeconds: 300, stormShrinkSeconds: 240, stormMovePauseSeconds: 240, stormSpeedMps: 0.8 } },
  NORMAL: { label: 'Normal', timing: { stormGraceSeconds: 300, stormHoldSeconds: 180, stormShrinkSeconds: 120, stormMovePauseSeconds: 120, stormSpeedMps: 1 } },
  FAST: { label: 'Fast', timing: { stormGraceSeconds: 120, stormHoldSeconds: 90, stormShrinkSeconds: 60, stormMovePauseSeconds: 60, stormSpeedMps: 1.5 } },
  TEST: { label: 'Test', timing: { stormGraceSeconds: 10, stormHoldSeconds: 10, stormShrinkSeconds: 10, stormMovePauseSeconds: 10, stormSpeedMps: 20 } },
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
  | { type: 'PLAYER_LOCATION'; data: Omit<PlayerLocation, 'receivedAt'> }
  | { type: 'PLAYER_LEFT'; playerId: number }
  | { type: 'STORM_STATE'; data: StormState }
  | { type: 'CREATE_TEAM'; data: { name: string } }
  | { type: 'JOIN_TEAM'; data: { teamId: number; playerId: number } };

export type ConnectionStatus = 'connecting' | 'connected' | 'reconnecting' | 'disconnected';

export const roomSettings = (room: Room): GameSettings => room.settings ?? DEFAULT_SETTINGS;
