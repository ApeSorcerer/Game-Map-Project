import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { useEffect, useRef, useState, type KeyboardEvent as ReactKeyboardEvent, type ReactNode, type RefObject } from 'react';
import { flushSync } from 'react-dom';

import { ConnectionStatus } from './components/ConnectionStatus';
import { ControlFlag } from './components/ControlFlag';
import { AlertIcon, ChevronDownIcon, CrosshairIcon, ExitIcon, LocationOffIcon, UsersIcon } from './components/icons';
import { PlayerAvatar } from './components/PlayerAvatar';
import { RoomCode } from './components/RoomCode';
import { Badge } from './components/ui/badge';
import { Button } from './components/ui/button';
import { Card } from './components/ui/card';
import { Collapsible, CollapsibleContent, CollapsibleTrigger } from './components/ui/collapsible';
import { Separator } from './components/ui/separator';
import { Spinner } from './components/ui/spinner';
import { cn } from './lib/utils';
import { playerColors } from './lib/playerColor';
<<<<<<< HEAD
import { isPowerupAllowedForTeam, VISIBILITY_LABELS, type GameSettings, type Player, type PlayerLocation, type BoundaryStatus} from './types';
=======
import { formatClock, stormAt, zoneRing } from './lib/storm';
import { isPowerupAllowedForTeam, VISIBILITY_LABELS, type GameSettings, type Player, type PlayerLocation } from './types';
>>>>>>> origin/storm-mode
import { useGeolocation, type GeolocationState } from './useGeolocation';
import type { GameSession } from './useGameSession';

import { drawBoundary } from './lib/boundary';
import uavIcon from '../assets/uav_black.png';
import seekAnDestroyIcon from '../assets/seek_and_destroy.png';


type Props = Pick<GameSession, 'isHost' | 'connection' | 'error' | 'locations' | 'leave' | 'reconnect' | 'reportPosition' |
  'useUav' | 'useSeekAndDestroy' | 'uavCooldownUntil' | 'uavCooldownStartedAt' | 'uavActiveUntil' | 'uavPending' |
  'uavAwaitingVisibility' | 'seekAndDestroyCooldownUntil' | 'seekAndDestroyCooldownStartedAt' | 'seekAndDestroyActiveUntil' |
<<<<<<< HEAD
  'seekAndDestroyPending' | 'endGame' | 'transferHost' | 'boundaryStatus' | 'outOfBoundsAlerts' | 'dismissOutOfBoundsAlert'> & {
=======
  'seekAndDestroyPending' | 'endGame' | 'storm' | 'inStorm'> & {
>>>>>>> origin/storm-mode

  room: NonNullable<GameSession['room']>;
  me: NonNullable<GameSession['me']>;
  settings: GameSettings;
};

// Leaflet treats string tooltip content as HTML, and player names are user input.
// The optional dot is the player's colour key; the text itself is a plain text node.
// A long name truncates on its own so a suffix like "(you)" stays readable.
function textLabel(name: string, color?: string, suffix?: string): HTMLElement {
  const label = document.createElement('span');
  label.className = 'player-label';
  if (color) {
    const dot = document.createElement('span');
    dot.className = 'player-dot';
    dot.style.backgroundColor = color;
    label.append(dot);
  }
  const text = document.createElement('span');
  text.className = 'player-label-name';
  text.textContent = name;
  label.append(text);
  if (suffix) {
    const extra = document.createElement('span');
    extra.className = 'player-label-suffix';
    extra.textContent = suffix;
    label.append(extra);
  }
  return label;
}

// read a design token so markers follow the light/dark palette
function token(name: string, fallback: string): string {
  return getComputedStyle(document.documentElement).getPropertyValue(name).trim() || fallback;
}

// a position nobody has refreshed for this long is drawn faded
const STALE_AFTER_MS = 45_000;
const MARKER_EDGE = '#fff';
// below this zoom other players' permanent labels pile into an unreadable heap, so they hide
const LABELS_MIN_ZOOM = 12;
const STORM_COLOR = '#6a3fc8';
const STORM_PANE = 'storm';
const WORLD: L.LatLngTuple[] = [[-85, -180], [-85, 180], [85, 180], [85, -180]];

const prefersReducedMotion = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches;

// Leaflet pans and zooms in JS, out of reach of the CSS reduced-motion rule. Only ever pass
// animate:false: animate:true would force an animated pan even for long jumps.
function motion(): { animate?: false } {
  return prefersReducedMotion() ? { animate: false } : {};
}

// a known position as bounds: the point, or the whole circle when it is only approximate
// (LatLng.toBounds, because Circle.getBounds needs the circle to be on a map already)
function locationBounds(loc: PlayerLocation): L.LatLngBounds {
  const at = L.latLng(loc.lat, loc.lng);
  return loc.approximate ? at.toBounds(loc.accuracy * 2) : L.latLngBounds(at, at);
}

// fitBounds padding that keeps framed positions clear of the floating top bar and bottom controls
function hudPadding(
  map: HTMLElement | null,
  topBar: HTMLElement | null,
  recenter: HTMLElement | null,
  sheet: HTMLElement | null,
): L.FitBoundsOptions {
  const margin = 24;
  if (!map || !topBar || !recenter) return { padding: [margin, margin] };
  const box = map.getBoundingClientRect();
  let top = topBar.getBoundingClientRect().bottom - box.top + margin;
  let bottom = box.bottom - recenter.getBoundingClientRect().top + margin;
  // An open sheet spanning most of a phone covers the lower map. On wide screens it is a side
  // column, and padding the whole bottom edge for it would squeeze the map for nothing.
  const panel = sheet?.getBoundingClientRect();
  if (panel && panel.height > 0 && panel.width > box.width / 2) bottom = Math.max(bottom, box.bottom - panel.top + margin);
  // a short landscape screen with notices stacked up must still leave room to fit into
  const room = box.height - 96;
  if (top + bottom > room) {
    const scale = room / (top + bottom);
    top *= scale;
    bottom *= scale;
  }
  return { paddingTopLeft: [margin, top], paddingBottomRight: [margin, bottom] };
}


function ActiveGame({ room, me, settings, isHost, connection, error, locations, leave, reconnect, reportPosition, useUav,
    useSeekAndDestroy, uavCooldownUntil, uavCooldownStartedAt, uavActiveUntil, uavPending,
    uavAwaitingVisibility, seekAndDestroyCooldownUntil, seekAndDestroyCooldownStartedAt, seekAndDestroyActiveUntil,
<<<<<<< HEAD
    seekAndDestroyPending, endGame, transferHost, boundaryStatus, outOfBoundsAlerts, dismissOutOfBoundsAlert }: Props) {
=======
    seekAndDestroyPending, endGame, storm, inStorm }: Props) {
>>>>>>> origin/storm-mode
  const currentPlayer = room.players.find(player => player.id === me.id) ?? me;

  const containerRef = useRef<HTMLDivElement>(null);
  const mapRef = useRef<L.Map | null>(null);
  const selfLayerRef = useRef<L.LayerGroup | null>(null);
  const othersLayerRef = useRef<L.LayerGroup | null>(null);
  const topBarRef = useRef<HTMLDivElement>(null);
  const recenterRef = useRef<HTMLButtonElement>(null);
  const sheetRef = useRef<HTMLDivElement>(null);
  const centeredRef = useRef(false);
  const boundaryLayerRef = useRef<L.LayerGroup | null>(null);
  const stormLayerRef = useRef<L.LayerGroup | null>(null);
  const [now, setNow] = useState(() => Date.now());
  const [cooldownNow, setCooldownNow] = useState(() => Date.now());
  const [targetPickerOpen, setTargetPickerOpen] = useState(false);
  const [hostPickerOpen, setHostPickerOpen] = useState(false);

  useEffect(() => {
    if (!targetPickerOpen) return;
    const closeOnEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setTargetPickerOpen(false);
    };
    window.addEventListener('keydown', closeOnEscape);
    return () => window.removeEventListener('keydown', closeOnEscape);
  }, [targetPickerOpen]);

  const geo = useGeolocation(reportPosition);
  const myCoords = geo.status === 'waiting' ? undefined : geo.coords;

  // create the map once
  useEffect(() => {
    if (!containerRef.current) return;
    const still = prefersReducedMotion();
    const map = L.map(containerRef.current, {
      center: [0, 0],
      zoom: 2,
      zoomControl: false,
      zoomAnimation: !still,
      fadeAnimation: !still,
      markerZoomAnimation: !still,
    });
    L.control.zoom({ position: 'bottomright' }).addTo(map);
    const syncLabels = () => map.getContainer().classList.toggle('labels-far', map.getZoom() < LABELS_MIN_ZOOM);
    map.on('zoomend', syncLabels);
    syncLabels();
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap contributors',
    }).addTo(map);
    mapRef.current = map;
    // above the tiles, below the boundary and markers
    map.createPane(STORM_PANE).style.zIndex = '350';
    stormLayerRef.current = L.layerGroup().addTo(map);
    boundaryLayerRef.current = L.layerGroup().addTo(map);
    selfLayerRef.current = L.layerGroup().addTo(map);
    othersLayerRef.current = L.layerGroup().addTo(map);
    return () => {
      map.remove();
      mapRef.current = null;
      centeredRef.current = false;
    };
  }, []);

  // draw the map boundary area, redraw if settings change
  useEffect(() => {
    if (boundaryLayerRef.current) drawBoundary(boundaryLayerRef.current, settings.boundary);
  }, [settings.boundary]);

  // re-render periodically so stale markers fade even when no messages arrive
  useEffect(() => {
    const interval = setInterval(() => setNow(Date.now()), 10_000);
    return () => clearInterval(interval);
  }, []);
  useEffect(() => {
    const interval = setInterval(() => setCooldownNow(Date.now()), 250);
    return () => clearInterval(interval);
  }, []);

  useEffect(() => {
    const layer = stormLayerRef.current;
    if (!layer) return;
    layer.clearLayers();
    if (!storm) return;
    const mask = L.polygon([], { pane: STORM_PANE, stroke: false, fillColor: STORM_COLOR, fillOpacity: 0.25, interactive: false }).addTo(layer);
    const nextZone = L.circle([0, 0], { pane: STORM_PANE, radius: 1, color: STORM_COLOR, weight: 2, dashArray: '8 8', fill: false, interactive: false });
    let timer: ReturnType<typeof setTimeout> | undefined;
    const draw = () => {
      const serverNow = Date.now() + storm.clockOffset;
      const state = stormAt(storm.plan, serverNow);
      mask.setLatLngs([WORLD, zoneRing(state.zone)]);
      if (state.next && !state.shrinking) {
        nextZone.setLatLng([state.next.center.lat, state.next.center.lng]).setRadius(state.next.radiusMeters);
        layer.addLayer(nextZone);
      } else {
        layer.removeLayer(nextZone);
      }
      if (state.endsAt !== null) timer = setTimeout(draw, state.shrinking ? 250 : state.endsAt - serverNow);
    };
    draw();
    return () => clearTimeout(timer);
  }, [storm]);

  // our own position
  useEffect(() => {
    const map = mapRef.current;
    const layer = selfLayerRef.current;
    if (!map || !layer) return;
    layer.clearLayers();
    if (!myCoords) return;
    const at: L.LatLngExpression = [myCoords.latitude, myCoords.longitude];
    const selfColor = token('--color-beacon', '#1a6bdb');
    //L.circle(at, { radius: myCoords.accuracy, color: selfColor, weight: 1, fillOpacity: 0.12, interactive: false }).addTo(layer);
    L.circleMarker(at, { radius: 8, stroke: false, fillColor: selfColor, fillOpacity: 0.45, interactive: false, className: 'self-pulse' }).addTo(layer);
    L.circleMarker(at, { radius: 8, color: MARKER_EDGE, weight: 3, fillColor: selfColor, fillOpacity: 1 })
      .bindTooltip(textLabel(me.name, selfColor, '(you)'), { direction: 'top', offset: [0, -8] })
      .addTo(layer);
    if (!centeredRef.current) {
      map.setView(at, 16, motion());
      centeredRef.current = true;
    }
  }, [myCoords, me.name]);

  // everyone else
  useEffect(() => {
    const layer = othersLayerRef.current;
    if (!layer) return;
    layer.clearLayers();
    const colors = playerColors(room.players);
    for (const player of room.players) {
      const loc = locations[player.id];
      if (player.id === me.id || !loc) continue;
      const stale = now - loc.receivedAt > STALE_AFTER_MS;
      const opacity = stale ? 0.4 : 1;
      const color = colors[player.id];
      const at: L.LatLngExpression = [loc.lat, loc.lng];
      if (loc.approximate) {
        L.circle(at, {
          radius: loc.accuracy,
          color,
          dashArray: '6 6',
          weight: 2,
          opacity,
          fillOpacity: 0.15 * opacity,
        })
          .bindTooltip(textLabel(player.name, color, '(somewhere here)'), {
            permanent: true,
            direction: 'center',
            className: 'other-label',
            opacity: stale ? 0.6 : 1,
          })
          .addTo(layer);
      } else {
        if (loc.inStorm) L.circleMarker(at, { radius: 13, color: STORM_COLOR, weight: 3, fill: false, opacity, interactive: false }).addTo(layer);
        L.circleMarker(at, { radius: 8, color: MARKER_EDGE, weight: 3, fillColor: color, fillOpacity: opacity, opacity })
          .bindTooltip(textLabel(player.name, color), {
            permanent: true,
            direction: 'top',
            offset: [0, -8],
            className: 'other-label',
            opacity: stale ? 0.6 : 1,
          })
          .addTo(layer);
      }
    }
  }, [locations, room.players, me.id, now]);

  // Without our own position the map would sit at world zoom with everyone's labels piled up,
  // so frame the other players once instead. Our first fix still centres on us (centeredRef).
  const framedOthersRef = useRef(false);
  const noOwnPosition = geo.status === 'error' && !myCoords;
  useEffect(() => {
    const map = mapRef.current;
    if (!map || !noOwnPosition || centeredRef.current || framedOthersRef.current) return;
    const bounds = L.latLngBounds([]);
    for (const loc of Object.values(locations)) if (loc.playerId !== me.id) bounds.extend(locationBounds(loc));
    if (!bounds.isValid()) return;
    map.fitBounds(bounds.pad(0.25), {
      maxZoom: 16,
      ...hudPadding(containerRef.current, topBarRef.current, recenterRef.current, sheetRef.current),
      ...motion(),
    });
    framedOthersRef.current = true;
  }, [noOwnPosition, locations, me.id]);

  const padding = () => hudPadding(containerRef.current, topBarRef.current, recenterRef.current, sheetRef.current);

  function recenter() {
    if (myCoords) mapRef.current?.setView([myCoords.latitude, myCoords.longitude], Math.max(mapRef.current.getZoom(), 16), motion());
  }


  // pan to a player picked in the list (positions arrive over the socket, so they may be off-screen)
  function locate(player: Player) {
    const map = mapRef.current;
    if (!map) return;
    if (player.id === me.id) return recenter();
    const loc = locations[player.id];
    if (!loc) return;
    // an approximate position is the whole circle, so frame all of it rather than its centre
    if (loc.approximate) map.fitBounds(locationBounds(loc), { maxZoom: 17, ...padding(), ...motion() });
    else map.setView([loc.lat, loc.lng], Math.max(map.getZoom(), 16), motion());
  }


  // every known position as one box, including ours; invalid while nobody has one
  const everyone = L.latLngBounds([]);
  for (const player of room.players) {
    const loc = locations[player.id];
    if (player.id !== me.id && loc) everyone.extend(locationBounds(loc));
  }
  if (myCoords) everyone.extend([myCoords.latitude, myCoords.longitude]);

  // zoom out just enough to show every known position
  function showEveryone() {
    if (everyone.isValid()) mapRef.current?.fitBounds(everyone.pad(0.25), { maxZoom: 17, ...padding(), ...motion() });
  }

  return (
    <div className="relative h-dvh w-full overflow-hidden bg-sunken">
      <h1 className="sr-only">Game Map</h1>
      <div ref={containerRef} className="game-map absolute inset-0 z-0" />

      {/* HUD: hugs the edges and lets map gestures through everywhere except its own controls */}
      <div className="pointer-events-none absolute inset-0 z-[1000] flex flex-col justify-between gap-3 pt-[max(0.75rem,env(safe-area-inset-top))] pr-[max(0.75rem,env(safe-area-inset-right))] pb-[calc(env(safe-area-inset-bottom)+1.75rem)] pl-[max(0.75rem,env(safe-area-inset-left))] sm:pt-[max(1rem,env(safe-area-inset-top))] sm:pr-[max(1rem,env(safe-area-inset-right))] sm:pl-[max(1rem,env(safe-area-inset-left))]">
        <div ref={topBarRef} className="flex flex-col items-start gap-2">
          <div className="flex w-full items-start justify-between gap-2">
            <div className="pointer-events-auto flex h-12 items-center gap-2.5 rounded-card bg-raised pr-1.5 pl-3 shadow-float sm:gap-3">
              <RoomCode code={room.roomCode} size="sm" />
              <Separator orientation="vertical" className="h-6 data-vertical:self-center" />
              <ConnectionStatus status={connection} compact="mobile" className="pr-2" />
            </div>
            <Button variant="float" size="sm" onClick={leave} className="pointer-events-auto h-12 px-3.5">
              <ExitIcon />
              Leave<span className="max-[379px]:sr-only"> game</span>
            </Button>
            {isHost && <Button variant="float" size="sm" onClick={endGame} className="pointer-events-auto h-12 px-3.5">End game</Button>}
          </div>

          {storm && <StormPill storm={storm} now={cooldownNow} />}
          {inStorm && (
            <Notice tone="alarm" role="alert" icon={<AlertIcon className="size-5 text-alarm-strong" />}>
              You're in the storm. Everyone can see you.
            </Notice>
          )}
          {connection === 'connecting' && (
            <Notice tone="info" icon={<Spinner size="sm" />} className="animate-fade-in-late">
              Connecting to the room…
            </Notice>
          )}
          {connection === 'reconnecting' && (
            <Notice tone="caution" icon={<Spinner size="sm" />}>
              Reconnecting… your position will sync when the link is back.
            </Notice>
          )}
          {connection === 'disconnected' && (
            <Notice
              tone="alarm"
              icon={<LocationOffIcon className="size-5" />}
              action={
                <Button variant="secondary" size="sm" onClick={reconnect}>
                  Reconnect
                </Button>
              }
            >
              Lost the link to the room. Others can't see you move.
            </Notice>
          )}
          {error && <Notice tone="caution" role="status" icon={<UsersIcon className="size-5" />}>{error}</Notice>}
          <GeoNotice geo={geo} />
          <BoundaryNotice status={boundaryStatus} />
          {isHost && outOfBoundsAlerts.map(alert => (
            <Notice
              key={alert.playerId}
              tone="alarm"
              role="alert"
              icon={<AlertIcon className="size-5 text-alarm-strong" />}
              action={
                <Button
                  variant="ghost"
                  size="sm"
                  aria-label={`Dismiss alert about ${alert.playerName}`}
                  onClick={() => dismissOutOfBoundsAlert(alert.playerId)}
                >
                    x
                </Button>
              }
            >
              {alert.playerName} is out of bounds.
            </Notice>
          ))}
        </div>

        <div className="flex items-end justify-between gap-3">
          <PlayerSheet
            panelRef={sheetRef}
            room={room}
            me={me}
            settings={settings}
            locations={locations}
            now={now}
            geo={geo}
            connection={connection}
            canShowEveryone={everyone.isValid()}
            onLocate={locate}
            onShowEveryone={showEveryone}
          />
          <div className="pointer-events-auto flex items-center gap-2">
            {isPowerupAllowedForTeam(settings, currentPlayer.teamId, 'UAV') && (
              <UavButton
                onClick={useUav}
                cooldownUntil={uavCooldownUntil}
                cooldownStartedAt={uavCooldownStartedAt}
                activeUntil={uavActiveUntil}
                pending={uavPending || uavAwaitingVisibility}
                now={cooldownNow}
              />
            )}
            {isPowerupAllowedForTeam(settings, currentPlayer.teamId, 'SeekAndDestroy') && (
              <SeekAndDestroyButton
                onClick={() => setTargetPickerOpen(true)}
                cooldownUntil={seekAndDestroyCooldownUntil}
                cooldownStartedAt={seekAndDestroyCooldownStartedAt}
                activeUntil={seekAndDestroyActiveUntil}
                pending={seekAndDestroyPending}
                now={cooldownNow}
              />
            )}
          </div>
          <Button
            ref={recenterRef}
            variant="float"
            size="lg"
            onClick={recenter}
            disabled={!myCoords}
            className="pointer-events-auto size-14 shrink-0 px-0 md:w-auto md:px-5"
          >
            <CrosshairIcon className="size-6" />
            <span className="sr-only md:not-sr-only">Recenter on me</span>
          </Button>
        </div>
      </div>
      {isHost && <Button variant="float" className="pointer-events-auto absolute right-4 top-20 z-[1000]" onClick={() => setHostPickerOpen(true)}>Transfer host</Button>}
      {(targetPickerOpen || hostPickerOpen) && (
        <div className="pointer-events-auto fixed inset-0 z-[2000] grid place-items-center bg-ink/55 p-4" onMouseDown={event => { if (event.target === event.currentTarget) { setTargetPickerOpen(false); setHostPickerOpen(false); } }}>
          <section role="dialog" aria-modal="true" aria-labelledby="seek-target-title" className="flex max-h-[min(82dvh,42rem)] w-full max-w-md flex-col overflow-hidden rounded-card border-2 border-rule bg-raised p-4 shadow-float">
            <h2 id="seek-target-title" className="text-xl font-extrabold text-ink">{hostPickerOpen ? 'Choose the new host' : 'Choose a target'}</h2>
            <p className="mt-1 text-sm text-ink-3">{hostPickerOpen ? 'Select a room member to transfer host permissions to.' : 'Select a player to reveal their location for the Seek and Destroy duration.'}</p>
            <div className="mt-4 min-h-0 flex-1 overflow-y-auto overscroll-contain">
              <div className="flex flex-col gap-2">
                {room.players.filter(player => player.id !== me.id).map(player => (
                  <Button key={player.id} variant="secondary" className="min-h-12 w-full justify-start px-4 text-left" onClick={() => {
                    if (hostPickerOpen) {
                      if (window.confirm(`Transfer host permissions to ${player.name}?`)) transferHost(player.id);
                      setHostPickerOpen(false);
                    } else {
                      useSeekAndDestroy(player.id);
                      setTargetPickerOpen(false);
                    }
                  }}>
                    <span className="truncate">{player.name}</span>
                  </Button>
                ))}
                {room.players.length <= 1 && <p className="rounded-control bg-sunken p-4 text-sm text-ink-3">No other players are in the room yet.</p>}
              </div>
            </div>
            <Button variant="ghost" className="mt-3 w-full" onClick={() => { setTargetPickerOpen(false); setHostPickerOpen(false); }}>Cancel</Button>
          </section>
        </div>
      )}
    </div>
  );
}

function SeekAndDestroyButton({ onClick, cooldownUntil, cooldownStartedAt, activeUntil, pending, now }: {
  onClick: () => void;
  cooldownUntil: number;
  cooldownStartedAt: number;
  activeUntil: number;
  pending: boolean;
  now: number;
}) {
  const remaining = Math.max(0, cooldownUntil - now);
  const activeRemaining = Math.max(0, activeUntil - now);
  const inCooldown = remaining > 0 && activeRemaining === 0;
  const total = Math.max(1, cooldownUntil - cooldownStartedAt);
  const progress = Math.min(1, remaining / total);
  return (
    <Button
      variant="float"
      size="icon-lg"
      aria-label={pending ? 'Activating Seek and Destroy' : activeRemaining > 0 ? `Seek and Destroy active: ${Math.ceil(activeRemaining / 1000)} seconds remaining` : inCooldown ? `Seek and Destroy cooldown: ${Math.ceil(remaining / 1000)} seconds remaining` : 'Use Seek and Destroy'}
      title={pending ? 'Activating Seek and Destroy' : activeRemaining > 0 ? `Seek and Destroy active for ${Math.ceil(activeRemaining / 1000)}s` : inCooldown ? `Seek and Destroy ready in ${Math.ceil(remaining / 1000)}s` : 'Seek and Destroy'}
      onClick={onClick}
      disabled={pending || activeRemaining > 0 || inCooldown}
      className="pointer-events-auto relative rounded-full disabled:opacity-100"
    >
      <img aria-hidden="true" src={seekAnDestroyIcon} alt="" className="size-full object-contain p-3" />
      {inCooldown && (
        <>
          <span aria-hidden="true" className="absolute inset-0 z-10 grid place-items-center rounded-full bg-raised/75 text-[10px] tabular-nums">
            {Math.ceil(remaining / 1000)}
          </span>
          <svg aria-hidden="true" viewBox="0 0 56 56" className="pointer-events-none absolute -inset-px z-20 size-[calc(100%+2px)] -rotate-90">
            <circle cx="28" cy="28" r="26" fill="none" stroke="currentColor" strokeOpacity="0.25" strokeWidth="3" />
            <circle cx="28" cy="28" r="26" fill="none" stroke="currentColor" strokeWidth="3" strokeDasharray={`${2 * Math.PI * 26}`} strokeDashoffset={`${2 * Math.PI * 26 * (1 - progress)}`} />
          </svg>
        </>
      )}
    </Button>
  );
}

function UavButton({ onClick, cooldownUntil, cooldownStartedAt, activeUntil, pending, now }: {
  onClick: () => void;
  cooldownUntil: number;
  cooldownStartedAt: number;
  activeUntil: number;
  pending: boolean;
  now: number;
}) {
  const remaining = Math.max(0, cooldownUntil - now);
  const activeRemaining = Math.max(0, activeUntil - now);
  const inCooldown = remaining > 0 && activeRemaining === 0 && (activeUntil === 0 || now >= activeUntil);
  const total = Math.max(1, cooldownUntil - cooldownStartedAt);
  const progress = Math.min(1, remaining / total);
  return (
    <Button
      variant="float"
      size="icon-lg"
      aria-label={pending ? 'Waiting for fresh player positions' : activeRemaining > 0 ? `UAV active: ${Math.ceil(activeRemaining / 1000)} seconds remaining` : inCooldown ? `UAV cooldown: ${Math.ceil(remaining / 1000)} seconds remaining` : 'Use UAV power up'}
      title={pending ? 'Waiting for fresh player positions' : activeRemaining > 0 ? `UAV active for ${Math.ceil(activeRemaining / 1000)}s` : inCooldown ? `UAV ready in ${Math.ceil(remaining / 1000)}s` : 'Use UAV'}
      onClick={onClick}
      disabled={pending || activeRemaining > 0 || inCooldown}
      className="pointer-events-auto relative rounded-full disabled:opacity-100"
    >
      <img aria-hidden="true" src={uavIcon} alt="" className="size-full object-contain p-3" />
      {activeRemaining > 0 && <span aria-hidden="true" data-uav-active-effect-slot className="pointer-events-none absolute inset-0 rounded-full" />}
      {inCooldown && (
        <>
          <span aria-hidden="true" className="absolute inset-0 z-10 grid place-items-center rounded-full bg-raised/75 text-[10px] tabular-nums">
            {Math.ceil(remaining / 1000)}
          </span>
          <svg aria-hidden="true" viewBox="0 0 56 56" className="pointer-events-none absolute -inset-px size-[calc(100%+2px)] -rotate-90">
            <circle cx="28" cy="28" r="26" fill="none" stroke="currentColor" strokeOpacity="0.25" strokeWidth="3" />
            <circle cx="28" cy="28" r="26" fill="none" stroke="currentColor" strokeWidth="3" strokeDasharray={`${2 * Math.PI * 26}`} strokeDashoffset={`${2 * Math.PI * 26 * (1 - progress)}`} />
          </svg>
        </>
      )}
    </Button>
  );
}

function StormPill({ storm, now }: { storm: NonNullable<Props['storm']>; now: number }) {
  const serverNow = now + storm.clockOffset;
  const state = stormAt(storm.plan, serverNow);
  const left = state.endsAt === null ? '' : formatClock((state.endsAt - serverNow) / 1000);
  const graceEnds = storm.plan.startedAt + storm.plan.graceMillis;
  let text = 'Final zone';
  if (state.shrinking) text = `Zone shrinking ${left}`;
  else if (serverNow < graceEnds) text = `Storm in ${left}`;
  else if (state.endsAt !== null) text = `Next shrink in ${left}`;
  return (
    <p role="timer" className="pointer-events-auto flex h-9 items-center gap-2 rounded-full bg-raised pr-3.5 pl-3 text-sm font-bold text-ink tabular-nums shadow-float">
      <span aria-hidden="true" className="size-2.5 rounded-full" style={{ backgroundColor: STORM_COLOR }} />
      {text}
    </p>
  );
}

const noticeTones = {
  caution: 'border-caution',
  alarm: 'border-alarm',
  info: 'border-transparent',
} as const;

/** One-line status card under the top bar; wraps to more lines only when it has to. */
function Notice({
  tone,
  icon,
  action,
  role,
  className,
  children,
}: {
  tone: keyof typeof noticeTones;
  icon: ReactNode;
  action?: ReactNode;
  role?: 'alert' | 'status';
  className?: string;
  children: ReactNode;
}) {
  return (
    <div
      role={role}
      className={cn(
        'pointer-events-auto flex max-w-md items-center gap-3 rounded-card border-2 bg-raised py-2 pr-2 pl-3 text-sm font-bold text-ink shadow-float',
        noticeTones[tone],
        !action && 'pr-3.5',
        className,
      )}
    >
      <span className="shrink-0 text-ink-2">{icon}</span>
      <span className="min-w-0 flex-1 py-1">{children}</span>
      {action}
    </div>
  );
}

function GeoNotice({ geo }: { geo: GeolocationState }) {
  if (geo.status === 'waiting') {
    return (
      <Notice tone="info" icon={<Spinner size="sm" className="text-beacon" />}>
        Finding your position…
      </Notice>
    );
  }
  if (geo.status === 'error') {
    return (
      <Notice tone="alarm" role="alert" icon={<LocationOffIcon className="size-5 text-alarm-strong" />}>
        {geo.message}
      </Notice>
    );
  }
  return null;
}

function BoundaryNotice({ status }: { status : BoundaryStatus }) {
  if (status.zone === 'SAFE') return null;
  const icon = <AlertIcon className="size-5" />;
  if (status.zone === 'NEAR_EDGE') {
    return (
      <Notice tone="caution" icon={icon}>
        You're near the edge of the play area.
      </Notice>
    );
  }
  if (!status.revealed) {
    return (
      <Notice tone="alarm" role="alert" icon={icon}>
        You're outside the play area. Get back in within 10 seconds or your location will be revealed.
      </Notice>
    );
  }
  return (
    <Notice tone="alarm" role="alert" icon={icon}>
      You're out of bounds.  Your location has been revealed to everyone.
    </Notice>
  );
}

type PlayerSheetProps = {
  panelRef: RefObject<HTMLDivElement | null>;
  room: Props['room'];
  me: Player;
  settings: GameSettings;
  locations: Record<number, PlayerLocation>;
  now: number;
  geo: GeolocationState;
  connection: Props['connection'];
  canShowEveryone: boolean;
  onLocate: (player: Player) => void;
  onShowEveryone: () => void;
};

/** Collapsible player list: a pill on phones (so the map stays clear), open by default on wide screens. */
function PlayerSheet({
  panelRef,
  room,
  me,
  settings,
  locations,
  now,
  geo,
  connection,
  canShowEveryone,
  onLocate,
  onShowEveryone,
}: PlayerSheetProps) {
  const [open, setOpen] = useState(() => window.matchMedia('(min-width: 768px)').matches);
  const toggleRef = useRef<HTMLButtonElement>(null);
  const count = room.players.length;
  const colors = playerColors(room.players);

  function status(player: Player): string {
    if (player.id === me.id) {
      if (settings.locationVisibility === 'TEAM_ONLY') return 'Hidden from others';
      if (geo.status === 'tracking') {
        // we still have a fix, but nobody receives it until the socket is back
        if (connection === 'reconnecting' || connection === 'disconnected') return `Sharing paused: ${connection}`;
        return settings.locationVisibility === 'VICINITY' ? 'Sharing your area' : 'Sharing your position';
      }
      return geo.status === 'waiting' ? 'Finding your position…' : 'Location unavailable';
    }
    const loc = locations[player.id];
    if (!loc) return 'No position yet';
    if (now - loc.receivedAt > STALE_AFTER_MS) return 'Not updated for a while';
    return loc.approximate ? 'Approximate area' : 'On the map';
  }

  // opening moves focus into the sheet (Show everyone, or the first findable player) so keyboard
  // users land on what they opened it for; the panel has to be rendered before it can take focus
  function onOpenChange(next: boolean) {
    if (!next) return setOpen(false);
    flushSync(() => setOpen(true));
    panelRef.current?.querySelector<HTMLButtonElement>('button:not(:disabled)')?.focus();
  }

  function closeOnEscape(event: ReactKeyboardEvent) {
    if (event.key !== 'Escape' || !open) return;
    event.stopPropagation();
    setOpen(false);
    toggleRef.current?.focus();
  }

  return (
    <Collapsible
      open={open}
      onOpenChange={onOpenChange}
      onKeyDown={closeOnEscape}
      className="pointer-events-auto flex min-w-0 flex-1 flex-col items-start gap-2 md:max-w-[22rem]"
    >
      <CollapsibleContent asChild>
        <Card
          ref={panelRef}
          variant="float"
          size="none"
          // stays mounted while it fades out; keep Tab out of a list that's on its way away
          inert={!open}
          // rises out of the toggle below it
          className="block max-h-[min(42dvh,26rem)] w-full max-w-[22rem] overflow-y-auto overscroll-contain duration-150 ease-snap data-open:animate-in data-open:fade-in-0 data-open:slide-in-from-bottom-2 data-closed:animate-out data-closed:fade-out-0 data-closed:slide-out-to-bottom-2"
        >
          <div className="flex items-center justify-between gap-2 border-b border-rule py-1.5 pr-1.5 pl-3.5">
            <p className="text-sm font-bold text-ink-2">Find a player</p>
            <Button variant="ghost" size="sm" onClick={onShowEveryone} disabled={!canShowEveryone} className="h-9 px-2.5 text-sm">
              Show everyone
            </Button>
          </div>
          <ul className="flex flex-col p-1.5">
            {room.players.map(player => {
              const findable = player.id === me.id ? geo.status !== 'waiting' && Boolean(geo.coords) : Boolean(locations[player.id]);
              return (
                <li key={player.id}>
                  <button
                    type="button"
                    disabled={!findable}
                    onClick={() => onLocate(player)}
                    className="flex min-h-12 w-full items-center gap-3 rounded-control px-2 py-1.5 text-left transition-colors duration-150 enabled:hover:bg-sunken enabled:active:bg-ink/8 focus-visible:-outline-offset-3 disabled:cursor-default"
                  >
                    <PlayerAvatar name={player.name} id={player.id} color={colors[player.id]} you={player.id === me.id} size="sm" />
                    <span className="flex min-w-0 flex-1 flex-col">
                      {/* only the name truncates, so "(you)" survives a long name */}
                      <span className="flex min-w-0 gap-1">
                        <span title={player.name} className="truncate font-bold text-ink">
                          {player.name}
                        </span>
                        {player.id === me.id && <span className="shrink-0 text-ink-3">(you)</span>}
                      </span>
                      {/* wraps rather than truncates: "Sharing paused: reconnecting" would lose its point */}
                      <span className="text-sm text-ink-3">{status(player)}</span>
                    </span>
                    {player.id === room.host.id && (
                      <Badge variant="flag">
                        <ControlFlag className="size-3.5" />
                        Host
                      </Badge>
                    )}
                  </button>
                </li>
              );
            })}
          </ul>
          <p className="border-t border-rule px-3.5 py-2.5 text-sm text-ink-3">
            <span className="font-bold text-ink-2">Location visibility:</span> {VISIBILITY_LABELS[settings.locationVisibility]}
          </p>
        </Card>
      </CollapsibleContent>

      <CollapsibleTrigger asChild>
        <Button ref={toggleRef} variant="float" size="sm" className="h-12 rounded-card pr-3 pl-3.5">
          <UsersIcon className="size-5 text-ink-2" />
          <span>
            {count} {count === 1 ? 'player' : 'players'}
          </span>
          <ChevronDownIcon className={cn('size-5 text-ink-3 transition-transform duration-200', !open && 'rotate-180')} />
        </Button>
      </CollapsibleTrigger>
    </Collapsible>
  );
}

export default ActiveGame;
