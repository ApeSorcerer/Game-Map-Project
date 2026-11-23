import { useCallback, useEffect, useId, useLayoutEffect, useRef, useState, type ReactNode } from 'react';


import { ApiError, createPreset, errorMessage, getAvailablePresets, signInHost } from '../api';
import { ConnectionStatus } from '../components/ConnectionStatus';
import { ControlFlag } from '../components/ControlFlag';
import { HostSignInCard } from '../components/HostSignInCard';
import { AlertIcon, CheckIcon, ChevronDownIcon, UsersIcon } from '../components/icons';
import { NumberStepper } from '../components/NumberStepper';
import { PlayerAvatar } from '../components/PlayerAvatar';
import { RoomCode } from '../components/RoomCode';
import { SelectField } from '../components/SelectField';
import { Alert, AlertDescription } from '../components/ui/alert';
import { Badge } from '../components/ui/badge';
import { Button } from '../components/ui/button';
import { Card, CardAction, CardEyebrow, CardHeader, CardTitle } from '../components/ui/card';
import { Spinner } from '../components/ui/spinner';
import { TextField } from '../components/TextField';
import { playerColors } from '../lib/playerColor';
import { cn } from '../lib/utils';
import { roomLink } from '../session';
import {
  LOCATION_ACCURACY_MAX,
  PLAYER_LIMIT_MAX,
  PLAYER_LIMIT_MIN,
  DEFAULT_SETTINGS,
  VISIBILITY_LABELS,
  POWERUP_LABELS,
  STORM_PACES,
  type Powerup,
  type StormPace,
  type GameSettings,
  type LocationVisibility,
  type GameBoundary,
  type GamePreset,
  type Team,
  type TeamPowerupSettings,
} from '../types';
import type { GameSession } from '../useGameSession';
import { BoundaryEditor } from '../components/BoundaryEditor';
import {validateBoundary } from '../lib/boundary';
import { stormLength } from '../lib/storm';
import { Collapsible, CollapsibleContent, CollapsibleTrigger } from '../components/ui/collapsible';


type Props = Pick<
  GameSession,
  'busy' | 'error' | 'errorField' | 'connection' | 'isHost' | 'saveSettings' | 'startGame' | 'reconnect'
  | 'createTeam' | 'assignTeam' | 'transferHost'
> & {
  room: NonNullable<GameSession['room']>;
  me: NonNullable<GameSession['me']>;
  settings: GameSettings;
};

export default function LobbyScreen(props: Props) {
  const { room, me, settings, isHost, busy, error, errorField, connection, startGame, reconnect } = props;
  // settings errors show in the settings form, everything else above the main action
  const settingsError = errorField === 'settings' ? error : null;
  const generalError = settingsError ? null : error;
  const spotsLeft = settings.playerLimit - room.players.length;
  // the host edited the settings form but hasn't saved; starting now would use the old settings
  const [unsavedChanges, setUnsavedChanges] = useState(false);
  const canStart = !busy && connection === 'connected' && !unsavedChanges;
  const colors = playerColors(room.players);
  const playersTitleId = useId();
  const settingsTitleId = useId();
  const hostPresets = useHostPresets(isHost ? me.id : null, me.name);

  return (
    // grid-cols-1 (minmax(0, 1fr)) so a long unbroken name truncates instead of widening the page on phones
    <div className="grid grid-cols-1 gap-4 md:grid-cols-[minmax(0,1.1fr)_minmax(0,1fr)] md:items-start md:gap-6">
      <div className="flex flex-col gap-4 md:gap-6">
        <RoomCode
          code={room.roomCode}
          shareUrl={roomLink(room.roomCode)}
          hint="Friends join with this code or the link."
          status={
            <div className="flex items-center gap-3">
              <ConnectionStatus status={connection} />
              {connection === 'disconnected' && (
                <Button variant="secondary" size="sm" onClick={reconnect}>
                  Reconnect
                </Button>
              )}
            </div>
          }
        />

        <Card asChild>
          <section aria-labelledby={playersTitleId}>
            <CardHeader>
              <CardTitle asChild>
                <h3 id={playersTitleId}>Players</h3>
              </CardTitle>
              <CardAction>
                <Badge title="Players in the room / player limit">
                  <UsersIcon />
                  {room.players.length} / {settings.playerLimit}
                </Badge>
              </CardAction>
            </CardHeader>
            <ul className="-my-1 flex flex-col divide-y divide-rule">
              {room.players.map(player => (
                <li key={player.id} className="flex min-h-14 items-center gap-3 py-2">
                  <PlayerAvatar name={player.name} id={player.id} color={colors[player.id]} you={player.id === me.id} />
                  {/* the name truncates on its own so "(you)" stays visible after a long name */}
                  <span className="flex min-w-0 flex-1 items-baseline gap-1 text-lg font-bold text-ink">
                    <span className="min-w-0 truncate" title={player.name}>
                      {player.name}
                    </span>
                    {player.id === me.id && <span className="shrink-0 font-normal text-ink-3">(you)</span>}
                  </span>
                  {player.id === me.id && (
                      <span className="shrink-0 font-normal text-ink-3">(you)</span>
                  )}
                  {player.id === room.host.id && (
                      <Badge variant="flag">
                        <ControlFlag className="size-3.5" />
                        Host
                      </Badge>
                  )}
                  {isHost && player.id !== me.id && <Button variant="ghost" size="sm" onClick={() => {
                    if (window.confirm(`Transfer host permissions to ${player.name}?`)) props.transferHost(player.id);
                  }}>Make host</Button>}
                </li>
              ))}
            </ul>
            <p className="text-sm text-ink-3">
              {spotsLeft > 0
                  ? `${spotsLeft} more ${spotsLeft === 1 ? 'player' : 'players'} can join.`
                  : 'The room is at its player limit.'}
            </p>
          </section>
        </Card>

        <TeamsPanel room={room} me={me} busy={busy} isHost={isHost} playersChooseTeams={settings.playersChooseTeams}
          onCreate={props.createTeam} onAssign={props.assignTeam} />
      </div>

      <div className="flex flex-col gap-4 md:gap-6">
        {isHost && hostPresets.needsSignIn && <HostSignInCard username={me.name} onSignIn={hostPresets.signIn} />}
        {isHost ? (
          // remount the form whenever the saved settings change so it never shows stale values
          <SettingsForm
            key={JSON.stringify(settings)}
            initial={settings}
            presets={hostPresets.presets}
            onSavePreset={hostPresets.savePreset}
            teams={Object.values(room.teams ?? {}).sort((a, b) => a.id - b.id)}
            // the backend has no settings (and enforces no limit) until the host saves once
            saved={room.settings !== null}
            busy={busy}
            error={settingsError}
            onSave={props.saveSettings}
            onChangedChange={setUnsavedChanges}
          />
        ) : (
          <Card asChild>
            <section aria-labelledby={settingsTitleId}>
              <CardHeader>
                <CardEyebrow>{room.settings ? 'Set by the host' : 'Default settings'}</CardEyebrow>
                <CardTitle asChild>
                  <h3 id={settingsTitleId}>Game settings</h3>
                </CardTitle>
              </CardHeader>
              <dl className="flex flex-col gap-2">
                <Setting term="Location visibility">{VISIBILITY_LABELS[settings.locationVisibility]}</Setting>
                {settings.locationVisibility === 'VICINITY' && (
                  <Setting term="Approximate location radius"><span className="font-mono tabular-nums">{settings.locationAccuracy} m</span></Setting>
                )}
                <Setting term="Player limit">
                  <span className="font-mono tabular-nums">{settings.playerLimit}</span>
                </Setting>
                <Setting term="Team selection">{settings.playersChooseTeams ? 'Players choose their own teams' : 'Host assigns teams'}</Setting>
                <Setting term="Team size">{settings.teamSize > 0 ? `${settings.teamSize} players per team` : 'No team size limit'}</Setting>
                {settings.locationVisibility === 'TEAM_ONLY' && <Setting term="Team visibility">
                  {!settings.teamVisibilityCustomized
                    ? 'Each team sees its own team only.'
                    : Object.values(room.teams ?? {}).map(team => {
                      const visibleIds = settings.teamVisibility?.[String(team.id)] ?? [];
                      const visibleNames = Object.values(room.teams ?? {})
                        .filter(target => visibleIds.includes(target.id))
                        .map(target => target.name);
                      return `${team.name}: own team${visibleNames.length ? ` and ${visibleNames.join(', ')}` : ''}`;
                    }).join('; ') || 'Create teams to configure visibility.'}
                </Setting>}
                <Setting term="Midgame joining">{settings.letPlayersJoinMidgame ? 'Allowed' : 'Closed'}</Setting>
                <Setting term="Powerups">{settings.allowPowerups ? 'Enabled' : 'Disabled'}</Setting>
                {settings.allowPowerups && <Setting term="Powerups enabled for team setup">{(Object.keys(POWERUP_LABELS) as Powerup[]).filter(powerup => settings.allowedPowerups[powerup]).map(powerup => POWERUP_LABELS[powerup]).join(', ') || 'None'}</Setting>}
                {settings.allowPowerups && settings.allowedPowerups.UAV && <Setting term="Default UAV duration / cooldown">{settings.UAV_duration_seconds}s / {settings.UAV_cooldown_seconds}s</Setting>}
                {settings.allowPowerups && settings.allowedPowerups.SeekAndDestroy && <Setting term="Default Seek and Destroy duration / cooldown">{settings.SeekAndDestroy_duration_seconds}s / {settings.SeekAndDestroy_cooldown_seconds}s</Setting>}
                {Object.values(room.teams ?? {}).sort((a, b) => a.id - b.id).map(team => {
                  const teamSettings = settings.teamPowerupSettings?.[team.id];
                  const allowed = teamSettings?.allowedPowerups ?? settings.allowedPowerups;
                  const enabled = (Object.keys(POWERUP_LABELS) as Powerup[]).filter(powerup => allowed[powerup]).map(powerup => POWERUP_LABELS[powerup]);
                  const uavTiming = allowed.UAV
                    ? ` · UAV ${teamSettings?.UAV_duration_seconds ?? settings.UAV_duration_seconds}s / ${teamSettings?.UAV_cooldown_seconds ?? settings.UAV_cooldown_seconds}s`
                    : '';
                  const seekTiming = allowed.SeekAndDestroy
                    ? ` · Seek and Destroy ${teamSettings?.SeekAndDestroy_duration_seconds ?? settings.SeekAndDestroy_duration_seconds}s / ${teamSettings?.SeekAndDestroy_cooldown_seconds ?? settings.SeekAndDestroy_cooldown_seconds}s`
                    : '';
                  return <Setting key={team.id} term={`${team.name} powerups`}>{`${enabled.join(', ') || 'None'}${uavTiming}${seekTiming}`}</Setting>;
                })}
                <Setting term="Storm">{settings.stormEnabled ? 'Enabled' : 'Disabled'}</Setting>
                {settings.stormEnabled && <>
                  <Setting term="Zone shrinking time">{STORM_PACES[settings.stormPace].label} · {stormLength(settings.stormPace, settings.stormPhases)}</Setting>
                  <Setting term="Number of shrinks"><span className="font-mono tabular-nums">{settings.stormPhases}</span></Setting>
                  <Setting term="Final zone radius"><span className="font-mono tabular-nums">{settings.stormFinalRadiusMeters} m</span></Setting>
                </>}
              </dl>
            </section>
          </Card>
        )}

        <ActionBar>
          {generalError && (
            <Alert variant="error">
              <AlertIcon />
              <AlertDescription>{generalError}</AlertDescription>
            </Alert>
          )}
          {isHost ? (
            <div className="flex flex-col gap-2">
              <Button size="lg" className="w-full" onClick={startGame} disabled={!canStart}>
                Start game
              </Button>
              <p className="text-center text-sm text-ink-3">
                {connection !== 'connected'
                  ? 'You can start as soon as the link to the room is up.'
                  : unsavedChanges
                    ? 'Save or undo your settings changes first.'
                    : 'Everyone in the room switches to the map.'}
              </p>
            </div>
          ) : (
            <p className="flex min-h-14 items-center gap-3 rounded-control bg-sunken px-4 py-3 font-bold text-ink-2">
              <Spinner className="text-flag" />
              <span className="min-w-0 [overflow-wrap:anywhere]">Waiting for {room.host.name} to start the game…</span>
            </p>
          )}
        </ActionBar>
      </div>
    </div>
  );
}

type SavePreset = (name: string, settings: GameSettings) => Promise<GamePreset>;

type HostPresets = {
  presets: GamePreset[];
  savePreset: SavePreset;
  /** The host has no valid sign-in on this browser, so only the built-in presets are available. */
  needsSignIn: boolean;
  signIn: (password: string) => Promise<void>;
};

/**
 * Loads the built-in and the host's saved presets, and adds newly saved custom ones to that list.
 * `hostId` picks which sign-in on this browser to use; null when we aren't the host.
 * An unreachable server just means no preset dropdown.
 */
function useHostPresets(hostId: number | null, username: string): HostPresets {
  const [presets, setPresets] = useState<GamePreset[]>([]);
  const [needsSignIn, setNeedsSignIn] = useState(false);
  // bumped after signing in, to load the host's own presets
  const [loadCount, setLoadCount] = useState(0);
  useEffect(() => {
    if (hostId === null) return;
    let cancelled = false;
    getAvailablePresets(hostId)
      .then(loaded => {
        if (cancelled) return;
        setPresets(loaded.presets);
        setNeedsSignIn(!loaded.signedIn);
      })
      .catch(() => { if (!cancelled) setPresets([]); });
    return () => { cancelled = true; };
  }, [hostId, loadCount]);
  const savePreset = useCallback<SavePreset>(async (name, settings) => {
    if (hostId === null) throw new Error('Only the host can save presets.');
    try {
      const created = await createPreset(hostId, name, settings);
      setPresets(previous => [...previous, created]);
      return created;
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) setNeedsSignIn(true);
      throw error;
    }
  }, [hostId]);
  const signIn = useCallback(async (password: string) => {
    if (hostId === null) return;
    const host = await signInHost(username, password, false);
    if (host.id !== hostId) throw new ApiError(`${host.username} isn’t the account hosting this room.`, 'password');
    setLoadCount(count => count + 1);
  }, [hostId, username]);
  return { presets, savePreset, needsSignIn, signIn };
}

function TeamsPanel({ room, me, busy, isHost, playersChooseTeams, onCreate, onAssign }: {
  room: NonNullable<GameSession['room']>;
  me: NonNullable<GameSession['me']>;
  busy: boolean;
  isHost: boolean;
  playersChooseTeams: boolean;
  onCreate: (name: string) => void;
  onAssign: (playerId: number, teamId: number) => void;
}) {
  const [name, setName] = useState('');
  const teams = Object.values(room.teams ?? {}).sort((a, b) => a.id - b.id);
  return (
      <Card asChild>
        <section>
            <CardHeader>
              <CardEyebrow>{isHost ? 'Host' : 'Team selection'}</CardEyebrow>
              <CardTitle>Teams</CardTitle>
            </CardHeader>
        {isHost && <form className="flex flex-col gap-3 sm:flex-row sm:items-end" onSubmit={event => {
          event.preventDefault();
          const trimmed = name.trim();
          if (!trimmed) return;
          onCreate(trimmed);
          setName('');
        }}>
          <TextField label="Team name" value={name} onChange={event => setName(event.target.value)} maxLength={24} disabled={busy} />
          <Button type="submit" variant="secondary" disabled={busy || !name.trim()}>Create team</Button>
        </form>}
        {teams.length === 0 ? (
          <p className="text-sm text-ink-3">{isHost ? 'Create a team, then assign players below.' : 'The host has not created any teams yet.'}</p>
        ) : (
          <>
            <ul className="flex flex-col divide-y divide-rule">
              {teams.map(team => <li key={team.id} className="flex items-center justify-between gap-3 py-2">
                <span className="font-bold text-ink">{team.name}</span><Badge>{room.players.filter(player => player.teamId === team.id).length} players</Badge>
              </li>)}
            </ul>
            {isHost && <div className="flex flex-col gap-3">
              {room.players.map(player => (
                <label key={player.id} className="grid grid-cols-[minmax(0,1fr)_minmax(8rem,1fr)] items-center gap-3 text-sm font-bold text-ink-2">
                  <span className="truncate">{player.name}{player.id === room.host.id ? ' (host)' : ''}</span>
                  <select
                    className="min-h-11 min-w-0 rounded-control border border-rule-strong bg-sunken px-3 text-base text-ink"
                    value={player.teamId && teams.some(team => team.id === player.teamId) ? player.teamId : ''}
                    disabled={busy}
                    aria-label={`Team for ${player.name}`}
                    onChange={event => { if (event.target.value) onAssign(player.id, Number(event.target.value)); }}
                  >
                    <option value="" disabled>No team</option>
                    {teams.map(team => <option key={team.id} value={team.id}>{team.name}</option>)}
                  </select>
                </label>
              ))}
            </div>}
            {!isHost && playersChooseTeams && <div className="flex flex-wrap gap-2">
              {teams.map(team => {
                const selected = room.players.find(player => player.id === me.id)?.teamId === team.id;
                return <Button key={team.id} variant={selected ? 'secondary' : 'default'} disabled={busy || selected}
                  onClick={() => onAssign(me.id, team.id)}>{selected ? `Joined ${team.name}` : `Join ${team.name}`}</Button>;
              })}
            </div>}
            {!isHost && !playersChooseTeams && <p className="text-sm text-ink-3">The host will assign teams.</p>}
          </>
        )}
        </section>
      </Card>
  );
}

/** Pinned to the bottom edge on phones so the main action is always under the thumb; in flow on wider screens. */
function ActionBar({ children }: { children: ReactNode }) {
  // a fixed bar takes no space, so reserve its real height (it grows when an error shows) for the page end
  const barRef = useRef<HTMLDivElement>(null);
  const [height, setHeight] = useState(0);
  useLayoutEffect(() => {
    const bar = barRef.current;
    if (!bar) return;
    const observer = new ResizeObserver(() => setHeight(bar.offsetHeight));
    observer.observe(bar);
    return () => observer.disconnect();
  }, []);

  return (
    <>
      <div aria-hidden="true" className="md:hidden" style={{ height }} />
      <div
        ref={barRef}
        className="fixed inset-x-0 bottom-0 z-10 border-t border-rule bg-paper/95 px-4 pt-3 pb-[max(0.75rem,env(safe-area-inset-bottom))] backdrop-blur-sm md:static md:z-auto md:border-0 md:bg-transparent md:p-0 md:backdrop-blur-none">
        <div className="mx-auto flex max-w-md flex-col gap-3 md:max-w-none">{children}</div>
      </div>
    </>
  );
}

function Setting({ term, children }: { term: string; children: ReactNode }) {
  return (
    <div className="flex flex-col gap-0.5 rounded-control bg-sunken px-3.5 py-3">
      <dt className="text-sm font-bold text-ink-3">{term}</dt>
      <dd className="text-lg font-bold text-ink">{children}</dd>
    </div>
  );
}

const LOCATION_ACCURACY_STEP = 10;

function normalizeTeamPowerupSettings(
  teams: Team[],
  configured: Record<number, TeamPowerupSettings>,
  defaults: TeamPowerupSettings,
): Record<number, TeamPowerupSettings> {
  return Object.fromEntries(teams.map(team => {
    const saved = configured[team.id];
    return [team.id, {
      allowedPowerups: {
        UAV: saved?.allowedPowerups?.UAV ?? defaults.allowedPowerups.UAV,
        SeekAndDestroy: saved?.allowedPowerups?.SeekAndDestroy ?? defaults.allowedPowerups.SeekAndDestroy,
      },
      UAV_cooldown_seconds: saved?.UAV_cooldown_seconds ?? defaults.UAV_cooldown_seconds,
      UAV_duration_seconds: saved?.UAV_duration_seconds ?? defaults.UAV_duration_seconds,
      SeekAndDestroy_cooldown_seconds: saved?.SeekAndDestroy_cooldown_seconds ?? defaults.SeekAndDestroy_cooldown_seconds,
      SeekAndDestroy_duration_seconds: saved?.SeekAndDestroy_duration_seconds ?? defaults.SeekAndDestroy_duration_seconds,
    }];
  }));
}

/**
 * Whether two sets of settings are the same as far as a preset is concerned. The boundary and the
 * per-team overrides are tied to a place and to this room's teams, so they are left out.
 */
function sameAsPreset(current: GameSettings, preset: GameSettings): boolean {
  return current.locationVisibility === preset.locationVisibility
    && current.playerLimit === preset.playerLimit
    && current.locationAccuracy === preset.locationAccuracy
    && current.playersChooseTeams === preset.playersChooseTeams
    && current.teamSize === preset.teamSize
    && current.letPlayersJoinMidgame === preset.letPlayersJoinMidgame
    && current.allowPowerups === preset.allowPowerups
    && (Object.keys(POWERUP_LABELS) as Powerup[]).every(
      powerup => Boolean(current.allowedPowerups[powerup]) === Boolean(preset.allowedPowerups?.[powerup]))
    && current.UAV_cooldown_seconds === preset.UAV_cooldown_seconds
    && current.UAV_duration_seconds === preset.UAV_duration_seconds
    && current.SeekAndDestroy_cooldown_seconds === preset.SeekAndDestroy_cooldown_seconds
    && current.SeekAndDestroy_duration_seconds === preset.SeekAndDestroy_duration_seconds
    && current.stormEnabled === preset.stormEnabled
    && current.stormPace === preset.stormPace
    && current.stormPhases === preset.stormPhases
    && current.stormFinalRadiusMeters === preset.stormFinalRadiusMeters;
}

const PRESET_NAME_MAX_LENGTH = 40;

type SettingsFormProps = {
  initial: GameSettings;
  presets: GamePreset[];
  /** Saves the given settings as a new custom preset for the host. */
  onSavePreset: SavePreset;
  teams: Team[];
  saved: boolean;
  busy: boolean;
  error: string | null;
  onSave: (settings: GameSettings) => Promise<void>;
  /** Called when the form starts or stops differing from the saved settings. */
  onChangedChange: (changed: boolean) => void;
};

function SettingsForm({ initial, presets, onSavePreset, teams, saved, busy, error, onSave, onChangedChange }: SettingsFormProps) {
  const titleId = useId();
  const [visibility, setVisibility] = useState<LocationVisibility>(initial.locationVisibility);
  // kept as text so the field can be cleared while typing
  const [limit, setLimit] = useState(String(initial.playerLimit));
  const [boundary, setBoundary] = useState<GameBoundary | null>(initial.boundary);
  const [locationAccuracy, setLocationAccuracy] = useState(String(initial.locationAccuracy));
  const [playersChooseTeams, setPlayersChooseTeams] = useState(initial.playersChooseTeams);
  const [teamSize, setTeamSize] = useState(String(initial.teamSize));
  const [teamVisibilityCustomized, setTeamVisibilityCustomized] = useState(initial.teamVisibilityCustomized ?? false);
  const [teamVisibility, setTeamVisibility] = useState<Record<string, number[]>>(initial.teamVisibility ?? {});
  const [letPlayersJoinMidgame, setLetPlayersJoinMidgame] = useState(initial.letPlayersJoinMidgame);
  const [allowPowerups, setAllowPowerups] = useState(initial.allowPowerups);
  const [allowedPowerups, setAllowedPowerups] = useState({
    UAV: initial.allowedPowerups.UAV,
    SeekAndDestroy: initial.allowedPowerups.SeekAndDestroy,
  });
  const [uavCooldown, setUavCooldown] = useState(String(initial.UAV_cooldown_seconds));
  const [uavDuration, setUavDuration] = useState(String(initial.UAV_duration_seconds));
  const [seekAndDestroyCooldown, setSeekAndDestroyCooldown] = useState(String(initial.SeekAndDestroy_cooldown_seconds));
  const [seekAndDestroyDuration, setSeekAndDestroyDuration] = useState(String(initial.SeekAndDestroy_duration_seconds));
  const [teamPowerupSettings, setTeamPowerupSettings] = useState(initial.teamPowerupSettings ?? {});
  const [teamPowerupsOpen, setTeamPowerupsOpen] = useState(false);
  const [stormEnabled, setStormEnabled] = useState(initial.stormEnabled);
  const [stormPace, setStormPace] = useState<StormPace>(initial.stormPace);
  const [stormPhases, setStormPhases] = useState(String(initial.stormPhases));
  const [stormFinalRadius, setStormFinalRadius] = useState(String(initial.stormFinalRadiusMeters));
  const stormAllowed = boundary?.type === 'CIRCLE';
  const stormOn = stormAllowed && stormEnabled;
  const [presetId, setPresetId] = useState('');
  // null while the preset name field is closed
  const [presetName, setPresetName] = useState<string | null>(null);
  const [savingPreset, setSavingPreset] = useState(false);
  const [presetError, setPresetError] = useState<string | null>(null);

  // Presets omit the boundary, so keep the drawn boundary when applying one.
  const applyPreset = (id: string) => {
    const preset = presets.find(candidate => String(candidate.id) === id);
    if (!preset) return;
    const next = preset.settings;
    setPresetId(id);
    setVisibility(next.locationVisibility);
    setLimit(String(next.playerLimit));
    if (next.boundary) setBoundary(next.boundary);
    setLocationAccuracy(String(next.locationAccuracy));
    setPlayersChooseTeams(next.playersChooseTeams);
    setTeamSize(String(next.teamSize));
    setTeamVisibilityCustomized(next.teamVisibilityCustomized ?? false);
    setTeamVisibility(next.teamVisibility ?? {});
    setLetPlayersJoinMidgame(next.letPlayersJoinMidgame);
    setAllowPowerups(next.allowPowerups);
    setAllowedPowerups({
      UAV: next.allowedPowerups.UAV ?? false,
      SeekAndDestroy: next.allowedPowerups.SeekAndDestroy ?? false,
    });
    setUavCooldown(String(next.UAV_cooldown_seconds));
    setUavDuration(String(next.UAV_duration_seconds));
    setSeekAndDestroyCooldown(String(next.SeekAndDestroy_cooldown_seconds));
    setSeekAndDestroyDuration(String(next.SeekAndDestroy_duration_seconds));
    setStormEnabled(next.stormEnabled);
    setStormPace(next.stormPace);
    setStormPhases(String(next.stormPhases));
    setStormFinalRadius(String(next.stormFinalRadiusMeters));
    setTeamPowerupSettings(next.teamPowerupSettings ?? {});
  };
  const currentTeamDefaults: TeamPowerupSettings = {
    allowedPowerups,
    UAV_cooldown_seconds: Number(uavCooldown),
    UAV_duration_seconds: Number(uavDuration),
    SeekAndDestroy_cooldown_seconds: Number(seekAndDestroyCooldown),
    SeekAndDestroy_duration_seconds: Number(seekAndDestroyDuration),
  };
  const initialTeamDefaults: TeamPowerupSettings = {
    allowedPowerups: {
      UAV: initial.allowedPowerups.UAV,
      SeekAndDestroy: initial.allowedPowerups.SeekAndDestroy,
    },
    UAV_cooldown_seconds: initial.UAV_cooldown_seconds,
    UAV_duration_seconds: initial.UAV_duration_seconds,
    SeekAndDestroy_cooldown_seconds: initial.SeekAndDestroy_cooldown_seconds,
    SeekAndDestroy_duration_seconds: initial.SeekAndDestroy_duration_seconds,
  };
  const currentTeamConfigs = normalizeTeamPowerupSettings(teams, teamPowerupSettings, currentTeamDefaults);
  const initialTeamConfigs = normalizeTeamPowerupSettings(teams, initial.teamPowerupSettings ?? {}, initialTeamDefaults);
  const changed = visibility !== initial.locationVisibility
    || Number(limit) !== initial.playerLimit
    || JSON.stringify(boundary) !== JSON.stringify(initial.boundary)
    || Number(locationAccuracy) !== initial.locationAccuracy
    || playersChooseTeams !== initial.playersChooseTeams
    || Number(teamSize) !== initial.teamSize
    || teamVisibilityCustomized !== (initial.teamVisibilityCustomized ?? false)
    || JSON.stringify(teamVisibility) !== JSON.stringify(initial.teamVisibility ?? {})
    || letPlayersJoinMidgame !== initial.letPlayersJoinMidgame
    || allowPowerups !== initial.allowPowerups
    || Object.keys(allowedPowerups).some(key => allowedPowerups[key as Powerup] !== initial.allowedPowerups[key as Powerup])
    || Number(uavCooldown) !== initial.UAV_cooldown_seconds
    || Number(uavDuration) !== initial.UAV_duration_seconds
    || Number(seekAndDestroyCooldown) !== initial.SeekAndDestroy_cooldown_seconds
    || Number(seekAndDestroyDuration) !== initial.SeekAndDestroy_duration_seconds
    || JSON.stringify(currentTeamConfigs) !== JSON.stringify(initialTeamConfigs)
    || stormOn !== initial.stormEnabled
    || stormPace !== initial.stormPace
    || Number(stormPhases) !== initial.stormPhases
    || Number(stormFinalRadius) !== initial.stormFinalRadiusMeters
  // unsaved defaults can be saved too, but they don't hold up starting the game
  const dirty = !saved || changed;
  const boundaryProblem = validateBoundary(boundary);
  const currentSettings: GameSettings = {
    locationVisibility: visibility,
    playerLimit: Number(limit),
    boundary,
    locationAccuracy: Number(locationAccuracy),
    playersChooseTeams,
    teamSize: Number(teamSize),
    teamVisibilityCustomized,
    teamVisibility,
    letPlayersJoinMidgame,
    allowPowerups,
    allowedPowerups,
    UAV_cooldown_seconds: Number(uavCooldown),
    UAV_duration_seconds: Number(uavDuration),
    SeekAndDestroy_cooldown_seconds: Number(seekAndDestroyCooldown),
    SeekAndDestroy_duration_seconds: Number(seekAndDestroyDuration),
    teamPowerupSettings: currentTeamConfigs,
    stormEnabled: stormOn,
    stormPace,
    stormPhases: Number(stormPhases),
    stormFinalRadiusMeters: Number(stormFinalRadius),
  };
  // only offer to save settings that aren't already the defaults or one of the presets
  const canSaveAsPreset = ![DEFAULT_SETTINGS, ...presets.map(preset => preset.settings)]
    .some(existing => sameAsPreset(currentSettings, existing));
  const trimmedPresetName = presetName?.trim() ?? '';

  const savePreset = async () => {
    if (!trimmedPresetName || boundaryProblem || savingPreset) return;
    setSavingPreset(true);
    setPresetError(null);
    try {
      const created = await onSavePreset(trimmedPresetName, {
        ...currentSettings,
      });
      setPresetId(String(created.id));
      setPresetName(null);
    } catch (saveError) {
      setPresetError(errorMessage(saveError));
    } finally {
      setSavingPreset(false);
    }
  };


  useEffect(() => {
    onChangedChange(changed);
  }, [changed, onChangedChange]);
  // the form remounts after every save; don't leave the lobby thinking there are edits
  useEffect(() => () => onChangedChange(false), [onChangedChange]);
  const minLimit = PLAYER_LIMIT_MIN;

  return (
    <Card asChild className="max-h-[min(75dvh,48rem)] gap-5 overflow-y-auto overscroll-contain">
      <form
        aria-labelledby={titleId}
        onSubmit={event => {
          event.preventDefault();
          if (boundaryProblem ) return; // catch bad form submit
          void onSave(currentSettings);
        }}
      >
        <CardHeader>
          <CardEyebrow>Host</CardEyebrow>
          <CardTitle asChild>
            <h3 id={titleId}>Game settings</h3>
          </CardTitle>
        </CardHeader>
        {presets.length > 0 && (
          <SelectField
            label="Preset"
            hint="Fills in the settings below. You can still adjust them before saving."
            placeholder="Choose a preset"
            value={presetId}
            disabled={busy}
            onValueChange={applyPreset}
            options={presets.map(preset => ({ value: String(preset.id), label: preset.name }))}
          />
        )}
        {presets.length > 0 && <p className="-mt-4 text-sm text-ink-3">Presets save shared settings, custom team visibility, and per-team powerup settings. This room’s boundary stays unchanged.</p>}
        <SelectField
          label="Location visibility"
          hint="Controls how everyone in the room shares their location."
          value={visibility}
          // a save remounts the form, which would drop edits made while it was in flight
          disabled={busy}
          onValueChange={value => setVisibility(value as LocationVisibility)}
          options={Object.entries(VISIBILITY_LABELS).map(([value, label]) => ({ value, label }))}
        />
        {visibility === 'TEAM_ONLY' && <SelectField
          label="Team visibility rules"
          hint="By default, each team sees only itself. Choose custom to set cross-team visibility."
          value={teamVisibilityCustomized ? 'custom' : 'own-team'}
          disabled={busy}
          onValueChange={value => setTeamVisibilityCustomized(value === 'custom')}
          options={[
            { value: 'own-team', label: 'Each team sees only its own team' },
            { value: 'custom', label: 'Customize team visibility' },
          ]}
        />}
        {visibility === 'TEAM_ONLY' && teamVisibilityCustomized && <fieldset className="flex flex-col gap-3 rounded-control border border-rule p-3">
          <legend className="px-1 font-bold text-ink">Custom team visibility</legend>
          {teams.length === 0
            ? <p className="text-sm text-ink-3">Create teams before configuring cross-team visibility.</p>
            : <p className="text-sm text-ink-3">Choose which other teams each team can see. Players always see their own team.</p>}
          {teams.map(viewerTeam => <div key={viewerTeam.id} className="flex flex-col gap-1.5">
            <span className="font-bold text-ink-2">{viewerTeam.name} can see</span>
            <div className="flex flex-wrap gap-x-4 gap-y-1">
              {teams.filter(targetTeam => targetTeam.id !== viewerTeam.id).map(targetTeam => {
                const visible = teamVisibility[String(viewerTeam.id)] ?? [];
                return <label key={targetTeam.id} className="flex min-h-9 items-center gap-2 text-ink-2">
                  <input type="checkbox" disabled={busy} checked={visible.includes(targetTeam.id)}
                    onChange={event => setTeamVisibility(previous => {
                      const current = previous[String(viewerTeam.id)] ?? [];
                      const next = event.target.checked
                        ? [...current, targetTeam.id]
                        : current.filter(id => id !== targetTeam.id);
                      return { ...previous, [String(viewerTeam.id)]: next.sort((a, b) => a - b) };
                    })} />
                  {targetTeam.name}
                </label>;
              })}
            </div>
          </div>)}
        </fieldset>}
        {visibility === 'VICINITY' && (
          <NumberStepper
            label="Approximate location radius"
            hint={`${LOCATION_ACCURACY_STEP} to ${LOCATION_ACCURACY_MAX} metres. Larger values show a less precise area.`}
            // starts on the step so round values like 100 or 150 are valid for the browser
            min={LOCATION_ACCURACY_STEP}
            max={LOCATION_ACCURACY_MAX}
            step={LOCATION_ACCURACY_STEP}
            value={locationAccuracy}
            onChange={setLocationAccuracy}
            disabled={busy}
            required
          />
        )}
        <NumberStepper
          label="Player limit"
          hint={`${minLimit} to ${PLAYER_LIMIT_MAX} players.`}
          min={minLimit}
          max={PLAYER_LIMIT_MAX}
          step={1}
          value={limit}
          onChange={setLimit}
          disabled={busy}
          required
        />


        <SelectField label="Midgame joining" hint="Allow players to enter after the game starts."
          value={letPlayersJoinMidgame ? 'allowed' : 'closed'} disabled={busy}
          onValueChange={value => setLetPlayersJoinMidgame(value === 'allowed')}
          options={[{ value: 'closed', label: 'Closed' }, { value: 'allowed', label: 'Allowed' }]} />
        <SelectField label="Powerups" hint="Enable powerups, then choose which teams can use each one."
          value={allowPowerups ? 'enabled' : 'disabled'} disabled={busy}
          onValueChange={value => setAllowPowerups(value === 'enabled')}
          options={[{ value: 'disabled', label: 'Disabled' }, { value: 'enabled', label: 'Enabled' }]} />
        {allowPowerups && <fieldset className="flex flex-col gap-2 rounded-control border border-rule p-3">
          <legend className="px-1 font-bold text-ink">Powerups enabled for team setup</legend>
          {(Object.keys(POWERUP_LABELS) as Powerup[]).map(powerup => <label key={powerup} className="flex min-h-9 items-center gap-2 text-ink-2">
            <input type="checkbox" checked={Boolean(allowedPowerups[powerup])} disabled={busy}
              onChange={event => setAllowedPowerups(prev => ({ ...prev, [powerup]: event.target.checked }))} />
            {POWERUP_LABELS[powerup]}
          </label>)}
        </fieldset>}
        {allowPowerups && allowedPowerups.UAV && <>
          <NumberStepper label="UAV duration" hint="How long the UAV stays active, in seconds." min={5} max={3600} step={5} value={uavDuration} onChange={setUavDuration} disabled={busy} required />
          <NumberStepper label="UAV cooldown" hint="Seconds before the UAV can be used again." min={0} max={86400} step={30} value={uavCooldown} onChange={setUavCooldown} disabled={busy} required />
        </>}
        {allowPowerups && allowedPowerups.SeekAndDestroy && <>
          <NumberStepper label="Seek and Destroy duration" hint="How long the selected target remains visible, in seconds." min={1} max={3600} step={5} value={seekAndDestroyDuration} onChange={setSeekAndDestroyDuration} disabled={busy} required />
          <NumberStepper label="Seek and Destroy cooldown" hint="Seconds before Seek and Destroy can be used again." min={0} max={86400} step={30} value={seekAndDestroyCooldown} onChange={setSeekAndDestroyCooldown} disabled={busy} required />
        </>}
        {allowPowerups && teams.length > 0 && <Collapsible open={teamPowerupsOpen} onOpenChange={setTeamPowerupsOpen} className="rounded-control border border-rule p-3">
          <CollapsibleTrigger asChild>
            <Button variant="ghost" className="w-full justify-between px-1 text-left">
              <span className="font-bold text-ink">Powerups by team</span>
              <ChevronDownIcon className={cn('size-5 text-ink-3 transition-transform duration-200', teamPowerupsOpen && 'rotate-180')} />
            </Button>
          </CollapsibleTrigger>
          <CollapsibleContent>
            <fieldset className="mt-3 flex flex-col gap-3">
              {teams.map(team => {
            const config = currentTeamConfigs[team.id];
            const updateConfig = (update: (previous: TeamPowerupSettings) => TeamPowerupSettings) => {
              setTeamPowerupSettings(previous => ({
                ...normalizeTeamPowerupSettings(teams, previous, currentTeamDefaults),
                [team.id]: update(currentTeamConfigs[team.id]),
              }));
            };
            return <div key={team.id} className="flex flex-col gap-2 border-t border-rule pt-3 first:border-0 first:pt-0">
              <p className="font-bold text-ink">{team.name}</p>
              {(Object.keys(POWERUP_LABELS) as Powerup[]).map(powerup => <label key={powerup} className="flex min-h-8 items-center gap-2 text-sm text-ink-2">
                <input type="checkbox" checked={Boolean(config.allowedPowerups[powerup])} disabled={busy || !allowedPowerups[powerup]}
                  onChange={event => updateConfig(previous => ({
                    ...previous,
                    allowedPowerups: { ...previous.allowedPowerups, [powerup]: event.target.checked },
                  }))} />
                {POWERUP_LABELS[powerup]}
              </label>)}
              {config.allowedPowerups.UAV && <div className="ml-6 flex flex-col gap-3">
                <NumberStepper label={`${team.name} UAV duration`} hint="Active time for this team, in seconds." min={1} max={3600} step={5} value={String(config.UAV_duration_seconds)} disabled={busy}
                  onChange={value => updateConfig(previous => ({ ...previous, UAV_duration_seconds: Number(value) }))} required />
                <NumberStepper label={`${team.name} UAV cooldown`} hint="Cooldown for this team, in seconds." min={0} max={86400} step={30} value={String(config.UAV_cooldown_seconds)} disabled={busy}
                  onChange={value => updateConfig(previous => ({ ...previous, UAV_cooldown_seconds: Number(value) }))} required />
              </div>}
              {config.allowedPowerups.SeekAndDestroy && <div className="ml-6 flex flex-col gap-3">
                <NumberStepper label={`${team.name} Seek and Destroy duration`} hint="Active time for this team's selected target, in seconds." min={1} max={3600} step={5} value={String(config.SeekAndDestroy_duration_seconds)} disabled={busy}
                  onChange={value => updateConfig(previous => ({ ...previous, SeekAndDestroy_duration_seconds: Number(value) }))} required />
                <NumberStepper label={`${team.name} Seek and Destroy cooldown`} hint="Cooldown for this team, in seconds." min={0} max={86400} step={30} value={String(config.SeekAndDestroy_cooldown_seconds)} disabled={busy}
                  onChange={value => updateConfig(previous => ({ ...previous, SeekAndDestroy_cooldown_seconds: Number(value) }))} required />
              </div>}
                </div>;
              })}
            </fieldset>
          </CollapsibleContent>
        </Collapsible>}
        <SelectField
          label="Team selection"
          hint="Choose whether players can pick their own team or the host assigns everyone."
          value={playersChooseTeams ? 'players' : 'host'}
          disabled={busy}
          onValueChange={value => setPlayersChooseTeams(value === 'players')}
          options={[
            { value: 'host', label: 'Host assigns teams' },
            { value: 'players', label: 'Players choose their team' },
          ]}
        />
        <NumberStepper
          label="Team size"
          hint={`0 means no size limit. Otherwise, choose 1 to ${PLAYER_LIMIT_MAX} players per team.`}
          min={0}
          max={PLAYER_LIMIT_MAX}
          step={1}
          value={teamSize}
          onChange={setTeamSize}
          disabled={busy}
          required
        />
        
        <BoundaryEditor value={boundary} onChange={setBoundary} disabled={busy} />

        <SelectField label="Storm"
          hint={stormAllowed ? 'A circle that shrinks during the game and becomes the play area border.' : 'The storm needs a circle play area.'}
          value={stormOn ? 'enabled' : 'disabled'} disabled={busy || !stormAllowed}
          onValueChange={value => setStormEnabled(value === 'enabled')}
          options={[{ value: 'disabled', label: 'Disabled' }, { value: 'enabled', label: 'Enabled' }]} />
        {stormOn && <>
          <SelectField label="Zone shrinking time" hint="Time until the zone reaches its final size."
            value={stormPace} disabled={busy}
            onValueChange={value => setStormPace(value as StormPace)}
            options={(Object.keys(STORM_PACES) as StormPace[]).map(pace => ({ value: pace, label: `${STORM_PACES[pace].label} · ${stormLength(pace, Number(stormPhases) || 1)}` }))} />
          <NumberStepper label="Number of shrinks" hint="1 to 8." min={1} max={8} step={1} value={stormPhases} onChange={setStormPhases} disabled={busy} required />
          <NumberStepper label="Final zone radius" hint="50 to 1000 metres." min={50} max={1000} step={10} value={stormFinalRadius} onChange={setStormFinalRadius} disabled={busy} required />
        </>}

        {!saved && <p className="-mt-1 text-sm text-ink-3">These are the default settings.</p>}
        {error && (
          <Alert variant="error">
            <AlertIcon />
            <AlertDescription>{error}</AlertDescription>
          </Alert>
        )}
        {canSaveAsPreset && presetName !== null && (
          <div className="flex flex-col gap-3 sm:flex-row sm:items-start">
            <TextField
              label="Preset name"
              className="flex-1"
              value={presetName}
              maxLength={PRESET_NAME_MAX_LENGTH}
              disabled={busy || savingPreset}
              error={presetError}
              autoFocus
              onChange={event => setPresetName(event.target.value)}
              // Enter would otherwise submit the whole settings form
              onKeyDown={event => {
                if (event.key === 'Enter') { event.preventDefault(); void savePreset(); }
                if (event.key === 'Escape') setPresetName(null);
              }}
            />
            <Button type="button" variant="secondary" className="sm:mt-7" loading={savingPreset}
              disabled={busy || savingPreset || !trimmedPresetName || boundaryProblem !== null}
              onClick={() => void savePreset()}>
              Save
            </Button>
          </div>
        )}
        <div className="flex flex-col gap-3 sm:flex-row">
          {canSaveAsPreset && presetName === null && (
            <Button type="button" variant="secondary" size="lg" className="w-full sm:flex-1" disabled={busy}
              onClick={() => { setPresetName(''); setPresetError(null); }}>
              Save preset
            </Button>
          )}
          <Button
            type="submit"
            variant="secondary"
            size="lg"
            disabled={busy || !dirty || boundaryProblem !== null}
            loading={busy}
            // "Saved" is a status, not a blocked action, so it keeps the normal cursor
            className={cn('w-full sm:flex-1', !dirty && !busy && 'border-go text-go-strong disabled:cursor-default disabled:opacity-100')}
          >
            {!dirty && !busy && <CheckIcon />}
            {busy ? 'Saving…' : dirty ? 'Save settings' : 'Saved'}
          </Button>
        </div>
      </form>
    </Card>
  );
}
