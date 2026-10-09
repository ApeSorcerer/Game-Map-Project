import { useEffect, useId, useLayoutEffect, useRef, useState, type ReactNode } from 'react';


import { ConnectionStatus } from '../components/ConnectionStatus';
import { ControlFlag } from '../components/ControlFlag';
import { AlertIcon, CheckIcon, UsersIcon } from '../components/icons';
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
  PLAYER_LIMIT_MAX,
  PLAYER_LIMIT_MIN,
  VISIBILITY_LABELS,
  type GameSettings,
  type LocationVisibility,
  type GameBoundary,
} from '../types';
import type { GameSession } from '../useGameSession';
import { BoundaryEditor } from '../components/BoundaryEditor';


type Props = Pick<
  GameSession,
  'busy' | 'error' | 'errorField' | 'connection' | 'isHost' | 'saveSettings' | 'startGame' | 'reconnect'
  | 'createTeam' | 'assignTeam'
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

        {isHost && (
            <TeamsPanel
                room={room}
                busy={busy}
                onCreate={props.createTeam}
                onAssign={props.assignTeam}
            />
        )}
      </div>

      <div className="flex flex-col gap-4 md:gap-6">
        {isHost ? (
          // remount the form whenever the saved settings change so it never shows stale values
          <SettingsForm
            key={`${settings.locationVisibility}-${settings.playerLimit}-${JSON.stringify(settings.boundary)}`}
            initial={settings}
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
                <Setting term="Player limit">
                  <span className="font-mono tabular-nums">{settings.playerLimit}</span>
                </Setting>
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

function TeamsPanel({ room, busy, onCreate, onAssign }: {
  room: NonNullable<GameSession['room']>;
  busy: boolean;
  onCreate: (name: string) => void;
  onAssign: (playerId: number, teamId: number) => void;
}) {
  const [name, setName] = useState('');
  const teams = Object.values(room.teams ?? {}).sort((a, b) => a.id - b.id);
  return (
      <Card asChild>
        <section>
            <CardHeader>
              <CardEyebrow>Host</CardEyebrow>
              <CardTitle>Teams</CardTitle>
            </CardHeader>
        <form className="flex flex-col gap-3 sm:flex-row sm:items-end" onSubmit={event => {
          event.preventDefault();
          const trimmed = name.trim();
          if (!trimmed) return;
          onCreate(trimmed);
          setName('');
        }}>
          <TextField label="Team name" value={name} onChange={event => setName(event.target.value)} maxLength={24} disabled={busy} />
          <Button type="submit" variant="secondary" disabled={busy || !name.trim()}>Create team</Button>
        </form>
        {teams.length === 0 ? (
          <p className="text-sm text-ink-3">Create a team, then assign players below.</p>
        ) : (
          <>
            <ul className="flex flex-col divide-y divide-rule">
              {teams.map(team => <li key={team.id} className="flex items-center justify-between gap-3 py-2">
                <span className="font-bold text-ink">{team.name}</span><Badge>{room.players.filter(player => player.teamId === team.id).length} players</Badge>
              </li>)}
            </ul>
            <div className="flex flex-col gap-3">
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
            </div>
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

type SettingsFormProps = {
  initial: GameSettings;
  saved: boolean;
  busy: boolean;
  error: string | null;
  onSave: (settings: GameSettings) => Promise<void>;
  /** Called when the form starts or stops differing from the saved settings. */
  onChangedChange: (changed: boolean) => void;
};

function SettingsForm({ initial, saved, busy, error, onSave, onChangedChange }: SettingsFormProps) {
  const titleId = useId();
  const [visibility, setVisibility] = useState<LocationVisibility>(initial.locationVisibility);
  // kept as text so the field can be cleared while typing
  const [limit, setLimit] = useState(String(initial.playerLimit));
  const [boundary, setBoundary] = useState<GameBoundary | null>(initial.boundary);
  const changed = 
    visibility !== initial.locationVisibility || 
    Number(limit) !== initial.playerLimit ||
    JSON.stringify(boundary) !== JSON.stringify(initial.boundary);
  // unsaved defaults can be saved too, but they don't hold up starting the game
  const dirty = !saved || changed;


  useEffect(() => {
    onChangedChange(changed);
  }, [changed, onChangedChange]);
  // the form remounts after every save; don't leave the lobby thinking there are edits
  useEffect(() => () => onChangedChange(false), [onChangedChange]);
  const minLimit = PLAYER_LIMIT_MIN;

  return (
    <Card asChild className="gap-5">
      <form
        aria-labelledby={titleId}
        onSubmit={event => {
          event.preventDefault();
          void onSave({ locationVisibility: visibility, playerLimit: Number(limit), boundary });
        }}
      >
        <CardHeader>
          <CardEyebrow>Host</CardEyebrow>
          <CardTitle asChild>
            <h3 id={titleId}>Game settings</h3>
          </CardTitle>
        </CardHeader>
        <SelectField
          label="Location visibility"
          hint="Controls how everyone in the room shares their location."
          value={visibility}
          // a save remounts the form, which would drop edits made while it was in flight
          disabled={busy}
          onValueChange={value => setVisibility(value as LocationVisibility)}
          options={Object.entries(VISIBILITY_LABELS).map(([value, label]) => ({ value, label }))}
        />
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
        <BoundaryEditor value={boundary} onChange={setBoundary} disabled={busy} />
        {!saved && <p className="-mt-1 text-sm text-ink-3">These are the default settings.</p>}
        {error && (
          <Alert variant="error">
            <AlertIcon />
            <AlertDescription>{error}</AlertDescription>
          </Alert>
        )}
        <Button
          type="submit"
          variant="secondary"
          size="lg"
          disabled={busy || !dirty}
          loading={busy}
          // "Saved" is a status, not a blocked action, so it keeps the normal cursor
          className={cn('w-full', !dirty && !busy && 'border-go text-go-strong disabled:cursor-default disabled:opacity-100')}
        >
          {!dirty && !busy && <CheckIcon />}
          {busy ? 'Saving…' : dirty ? 'Save settings' : 'Saved'}
        </Button>
      </form>
    </Card>
  );
}
