import { useCallback, useEffect, useEffectEvent, useRef, useState } from 'react';

import * as api from './api';
import {
  clearSession,
  deviceId,
  loadSession,
  ROOM_CODE_PATTERN,
  newPlayerId,
  rotateDeviceId,
  roomCodeFromUrl,
  saveSession,
  setUrlRoom,
} from './session';
import {
  isPowerupAllowedForTeam,
  roomSettings,
  type ConnectionStatus,
  type GameSettings,
  type Player,
  type PlayerLocation,
  type Room,
  type SocketMessage,
  type BoundaryStatus,
  type OutOfBoundsAlert,
  type StormPlan,
} from './types';

export type View = 'restoring' | 'home' | 'join' | 'lobby' | 'game' | 'finished';

const MAX_NAME_LENGTH = 24;
const RECONNECT_ATTEMPTS = 8;
// location messages go out at most this often, and at least this often while playing
const LOCATION_MIN_INTERVAL_MS = 3_000;
const LOCATION_HEARTBEAT_MS = 10_000;
// VICINITY players are snapped to a grid of this size (about 220 m north-south)
//const VICINITY_GRID_DEG = 0.002;
//const VICINITY_RADIUS_M = 250;

function validateName(raw: string): string {
  const name = raw.trim();
  if (!name) throw new api.ApiError('Enter a username.', 'name');
  if (name.length > MAX_NAME_LENGTH) {
    throw new api.ApiError(`Usernames can be at most ${MAX_NAME_LENGTH} characters.`, 'name');
  }
  return name;
}

function initialView(): View {
  const stored = loadSession();
  const urlCode = roomCodeFromUrl();
  // a link to a different room than the stored one means the player wants to join that one instead
  if (stored && (!urlCode || urlCode === stored.roomCode)) return 'restoring';
  return urlCode ? 'join' : 'home';
}

export function useGameSession() {
  const [view, setView] = useState<View>(initialView);
  const [room, setRoom] = useState<Room | null>(null);
  const [me, setMe] = useState<Player | null>(null);
  const [playerToken, setPlayerToken] = useState<string | null>(() => loadSession()?.token ?? null);
  const [name, setNameValue] = useState(() => loadSession()?.player.name ?? '');
  const [code, setCodeValue] = useState(() => roomCodeFromUrl() ?? '');
  const [busy, setBusy] = useState(false);
  const [failure, setFailure] = useState<{ message: string; field: api.ErrorField | null } | null>(null);
  const error = failure?.message ?? null;
  const errorField = failure?.field ?? null;
  const showError = (message: string | null, field: api.ErrorField | null = null) =>
    setFailure(message === null ? null : { message, field });
  useEffect(() => {
    if (!failure || /host disconnected/i.test(failure.message)
      || failure.message === 'A player reconnected.'
      || /player disconnected/i.test(failure.message)) return;
    const timeout = window.setTimeout(() => setFailure(current => current === failure ? null : current), 2500);
    return () => window.clearTimeout(timeout);
  }, [failure]);
  const [connection, setConnection] = useState<ConnectionStatus>('disconnected');
  const [connectAttempt, setConnectAttempt] = useState(0);
  const [locations, setLocations] = useState<Record<number, PlayerLocation>>({});
  const [uavCooldownUntil, setUavCooldownUntil] = useState(0);
  const [uavCooldownStartedAt, setUavCooldownStartedAt] = useState(0);
  const [uavActiveUntil, setUavActiveUntil] = useState(0);
  const [uavAwaitingVisibility, setUavAwaitingVisibility] = useState(false);
  const [uavPending, setUavPending] = useState(false);
  const [seekAndDestroyCooldownUntil, setSeekAndDestroyCooldownUntil] = useState(0);
  const [seekAndDestroyCooldownStartedAt, setSeekAndDestroyCooldownStartedAt] = useState(0);
  const [seekAndDestroyActiveUntil, setSeekAndDestroyActiveUntil] = useState(0);
  const [seekAndDestroyPending, setSeekAndDestroyPending] = useState(false);
  const [seekAndDestroyTargetId, setSeekAndDestroyTargetId] = useState<number | null>(null);
  const [boundaryStatus, setBoundaryStatus] = useState<BoundaryStatus>({ zone: 'SAFE', revealed: false });
  const [outOfBoundsAlerts, setOutOfBoundsAlerts] = useState<OutOfBoundsAlert[]>([]);
  const [storm, setStorm] = useState<{ plan: StormPlan; clockOffset: number } | null>(null);

  const socketRef = useRef<WebSocket | null>(null);
  // last fix from this device and when we last shared it
  const latestCoords = useRef<GeolocationCoordinates | null>(null);
  const lastSentAt = useRef(0);
  const roomCode = room?.roomCode ?? null;
  // lets async callbacks check whether we're still in the room they started in
  const roomCodeRef = useRef(roomCode);
  useEffect(() => {
    roomCodeRef.current = roomCode;
  }, [roomCode]);
  const myId = me?.id ?? null;
  const isHost = me !== null && room !== null && room.host.id === me.id;

  const resetToHome = useCallback((message: string | null = null) => {
    setRoom(null);
    setMe(null);
    setPlayerToken(null);
    setLocations({});
    setBoundaryStatus({ zone: 'SAFE', revealed: false});
    setOutOfBoundsAlerts([]);
    setStorm(null);
    latestCoords.current = null;
    setConnection('disconnected');
    setFailure(message === null ? null : { message, field: null });
    setView('home');
    clearSession();
  }, []);

  // ---- restore a session after a reload -------------------------------------------------

  useEffect(() => {
    const stored = loadSession();
    if (!stored) return;
    const urlCode = roomCodeFromUrl();
    if (urlCode && urlCode !== stored.roomCode) {
      clearSession();
      return;
    }
    let ignore = false;
    const requireFreshJoin = () => {
      if (deviceId() === stored.player.id) rotateDeviceId();
      clearSession();
      setNameValue(stored.player.name);
      setCodeValue(stored.roomCode);
      setFailure({ message: 'Your previous player session expired. Rejoin the room to continue.', field: null });
      setView('join');
    };

    if (!stored.token) {
      requireFreshJoin();
      return;
    }

    api
      .joinRoom(stored.roomCode, stored.player, stored.token)
      .then(({ room: found, player }) => {
        if (ignore) return;
        if (!found || !found.players.some(p => p.id === stored.player.id)) {
          resetToHome('Your previous room no longer exists.');
          return;
        }
        setRoom(found);
        setMe(player);
        setPlayerToken(api.takePlayerToken());
        setView(found.status === 'FINISHED' ? 'finished' : found.status === 'IN_PROGRESS' ? 'game' : 'lobby');
      })
      .catch(err => {
        if (ignore) return;
        if (err instanceof api.ApiError && (err.status === 401 || err.status === 403)) {
          requireFreshJoin();
          return;
        }
        if (err instanceof api.ApiError && err.status === 404) {
          resetToHome('Your previous room no longer exists.');
          return;
        }
        // keep the stored session: the room may well still exist, and reloading tries again
        setFailure({ message: `${api.errorMessage(err)} Reload the page to rejoin your room.`, field: null });
        setView('home');
      });
    return () => {
      ignore = true;
    };
  }, [resetToHome]);

  // keep the URL and the stored session in step with where we are
  useEffect(() => {
    if (view === 'lobby' || view === 'game' || view === 'finished') {
      if (roomCode) setUrlRoom(roomCode);
    } else if (view === 'home') {
      setUrlRoom(null);
    }
  }, [view, roomCode]);

  useEffect(() => {
    if (roomCode && me && (view === 'lobby' || view === 'game' || view === 'finished')) {
      saveSession({ roomCode, player: me, inGame: view === 'game', token: playerToken ?? undefined });
    }
  }, [roomCode, me, playerToken, view]);

  // ---- websocket ----------------------------------------------------------------------------

  const send = useCallback((message: SocketMessage): boolean => {
    const socket = socketRef.current;
    if (socket?.readyState !== WebSocket.OPEN) return false;
    socket.send(JSON.stringify(message));
    return true;
  }, []);

  const refreshRoom = useEffectEvent(async () => {
    if (!roomCode) return;
    try {
      const fresh = await api.getRoom(roomCode);
      if (roomCodeRef.current !== roomCode) return;
      if (!fresh) resetToHome('The room no longer exists.');
      else {
        setRoom(fresh);
        if (fresh.status === 'FINISHED') setView('finished');
        else if (fresh.status === 'IN_PROGRESS') setView('game');
      }
    } catch {
      // keep the room we have; the next update will try again
    }
  });

  const acknowledgeEmptyRoomUav = () => {
    // The server normally waits for another player's fresh location before starting the UAV.
    // With no other participants, there is no position update that can satisfy that wait.
    if (!room || room.players.some(player => player.id !== myId)) return false;
    if (!send({ type: 'POWERUP_VISIBILITY_READY' })) return false;
    setUavAwaitingVisibility(false);
    setUavPending(true);
    return true;
  };

  const onSocketMessage = useEffectEvent((message: SocketMessage) => {
    if (message.type === 'GAME_END_RESULT' || message.type === 'GAME_ACTION_RESULT' || message.type === 'ERROR') {
      if (!message.success) showError(message.message ?? 'That action could not be completed.');
      return;
    }
    const clearSeekTargetIfNoLongerVisible = (targetId: number | null | undefined) => {
      if (targetId == null) return;
      const target = room?.players.find(player => player.id === targetId);
      const viewer = room?.players.find(player => player.id === myId) ?? me;
      const visibility = room ? roomSettings(room).locationVisibility : 'NONE';
      const normallyVisible = visibility === 'EXACT' || visibility === 'VICINITY'
        || (visibility === 'TEAM_ONLY' && viewer?.teamId !== undefined && viewer.teamId > 0 && target?.teamId === viewer.teamId);
      if (normallyVisible) return;
      setLocations(previous => {
        if (!(targetId in previous)) return previous;
        const next = { ...previous };
        delete next[targetId];
        return next;
      });
    };
    if (message.type === 'LOCATION_REFRESH_REQUEST') {
      publishLocation(true);
      return;
    }
    if (message.type === 'POWERUP_RESULT' || message.type === 'POWERUP_ACTIVE' || message.type === 'POWERUP_ENDED' || message.type === 'POWERUP_STATE') {
      console.info('[powerup] Backend response:', message);
      if (message.type === 'POWERUP_STATE' && message.powerUpType === 'UAV') {
        const now = Date.now();
        const activeSeconds = Math.max(0, message.activeSecondsRemaining);
        const cooldownSeconds = Math.max(0, message.cooldownSecondsRemaining);
        const acknowledged = message.waitingForVisibility && acknowledgeEmptyRoomUav();
        setUavAwaitingVisibility(message.waitingForVisibility && !acknowledged);
        setUavActiveUntil(activeSeconds > 0 ? now + activeSeconds * 1000 : 0);
        setUavCooldownStartedAt(activeSeconds > 0 ? now + activeSeconds * 1000 : now);
        setUavCooldownUntil(now + cooldownSeconds * 1000);
        setUavPending(acknowledged);
        return;
      }
      if (message.type === 'POWERUP_STATE' && message.powerUpType === 'SeekAndDestroy') {
        const now = Date.now();
        const activeSeconds = Math.max(0, message.activeSecondsRemaining);
        if (!message.active) clearSeekTargetIfNoLongerVisible(seekAndDestroyTargetId);
        setSeekAndDestroyTargetId(message.active ? message.targetPlayerId ?? seekAndDestroyTargetId : null);
        setSeekAndDestroyActiveUntil(activeSeconds > 0 ? now + activeSeconds * 1000 : 0);
        setSeekAndDestroyCooldownStartedAt(activeSeconds > 0 ? now + activeSeconds * 1000 : now);
        setSeekAndDestroyCooldownUntil(now + Math.max(0, message.cooldownSecondsRemaining) * 1000);
        setSeekAndDestroyPending(false);
        return;
      }
      if (message.type === 'POWERUP_RESULT') {
        if (!message.powerUpType || message.powerUpType === 'UAV') setUavPending(false);
        if (message.powerUpType === 'SeekAndDestroy') {
          setSeekAndDestroyPending(false);
          if (!message.success) {
            clearSeekTargetIfNoLongerVisible(seekAndDestroyTargetId);
            setSeekAndDestroyTargetId(null);
          }
        }
        if (message.powerUpType === 'UAV') {
          if (message.success) {
            const waitingForVisibility = message.waitingForVisibility === true;
            const acknowledged = waitingForVisibility && acknowledgeEmptyRoomUav();
            setUavAwaitingVisibility(waitingForVisibility && !acknowledged);
          } else {
            setUavAwaitingVisibility(false);
            setUavActiveUntil(0);
            setUavCooldownStartedAt(0);
            setUavCooldownUntil(0);
          }
        }
      }
      if (message.type === 'POWERUP_ACTIVE' && message.powerUpType === 'UAV') {
        const now = Date.now();
        setUavPending(false);
        setUavAwaitingVisibility(false);
        setUavActiveUntil(now + Math.max(0, message.durationSeconds) * 1000);
        setUavCooldownStartedAt(now + Math.max(0, message.durationSeconds) * 1000);
        setUavCooldownUntil(now + (Math.max(0, message.durationSeconds) + Math.max(0, message.cooldownSeconds)) * 1000);
      }
      if (message.type === 'POWERUP_ACTIVE' && message.powerUpType === 'SeekAndDestroy') {
        const now = Date.now();
        setSeekAndDestroyPending(false);
        setSeekAndDestroyActiveUntil(now + Math.max(0, message.durationSeconds) * 1000);
        setSeekAndDestroyCooldownStartedAt(now + Math.max(0, message.durationSeconds) * 1000);
        setSeekAndDestroyCooldownUntil(now + (Math.max(0, message.durationSeconds) + Math.max(0, message.cooldownSeconds)) * 1000);
      }
      if (message.type === 'POWERUP_ENDED' && message.powerUpType === 'UAV') {
        const now = Date.now();
        setUavAwaitingVisibility(false);
        setUavActiveUntil(0);
        setUavCooldownStartedAt(now);
        setUavCooldownUntil(now + Math.max(0, message.cooldown) * 1000);
        if (room) {
          const visibility = roomSettings(room).locationVisibility;
          if (visibility === 'NONE') {
            setLocations({});
          } else if (visibility === 'TEAM_ONLY') {
            const myTeamId = me?.teamId;
            setLocations(previous => Object.fromEntries(
              Object.entries(previous).filter(([playerId]) => {
                const teammate = room.players.find(player => player.id === Number(playerId));
                return myTeamId !== undefined && teammate?.teamId === myTeamId;
              }),
            ));
          }
        }
      }
      if (message.type === 'POWERUP_ENDED' && message.powerUpType === 'SeekAndDestroy') {
        const now = Date.now();
        clearSeekTargetIfNoLongerVisible(message.targetPlayerId ?? seekAndDestroyTargetId);
        setSeekAndDestroyTargetId(null);
        setSeekAndDestroyActiveUntil(0);
        setSeekAndDestroyCooldownStartedAt(now);
        setSeekAndDestroyCooldownUntil(now + Math.max(0, message.cooldown) * 1000);
      }
      return;
    }
    switch (message.type) {
      case 'LOBBY_UPDATE': {
        if (!message.data) break;
        const updatedRoom = api.normalizeRoom(message.data);
        if (updatedRoom.roomCode !== roomCode) break;
        // e.g. we left from another tab with the same session
        if (myId !== null && !updatedRoom.players.some(p => p.id === myId)) {
          resetToHome('You are no longer in this room.');
          break;
        }
        if (myId !== null) {
          const updatedMe = updatedRoom.players.find(player => player.id === myId);
          if (updatedMe) setMe(updatedMe);
        }
        setRoom(updatedRoom);
        if (updatedRoom.status === 'FINISHED') setView('finished');
        break;
      }
      case 'GAME_START':
        if (room && message.from === room.host.id) {
          // take the settings from the start message so location sharing never runs on stale settings
          setRoom(prev => (prev?.roomCode === room.roomCode ? { ...prev, settings: message.settings ?? prev.settings, status: 'IN_PROGRESS' } : prev));
          setView(v => (v === 'lobby' ? 'game' : v));
        }
        break;
      case 'GAME_END':
        setRoom(prev => prev ? { ...prev, status: 'FINISHED' } : prev);
        setView('finished');
        break;
      case 'HOST_LEFT':
        resetToHome('The host left the room.');
        break;
      case 'HOST_DISCONNECTED':
        showError(message.message);
        break;
      case 'PLAYER_DISCONNECTED':
        showError(message.message);
        window.setTimeout(() => setFailure(current => current?.message === message.message ? null : current), 3000);
        break;
      case 'PLAYER_RECONNECTED':
        showError('A player reconnected.');
        window.setTimeout(() => setFailure(current => current?.message === 'A player reconnected.' ? null : current), 3000);
        break;
      case 'PLAYER_LOCATION':
        if (message.data.playerId !== myId) {
          if (uavAwaitingVisibility) {
            setUavAwaitingVisibility(false);
            setUavPending(true);
            send({ type: 'POWERUP_VISIBILITY_READY' });
          }
          setLocations(prev => ({ ...prev, [message.data.playerId]: { ...message.data, receivedAt: Date.now() } }));
        }
        break;
      case 'PLAYER_LEFT':
        setLocations(prev => {
          const next = { ...prev };
          delete next[message.playerId];
          return next;
        });
        break;
      case 'BOUNDARY_STATUS' :
        setBoundaryStatus({ zone: message.zone, revealed: message.revealed });
        break;
      case 'PLAYER_OUT_OF_BOUNDS':
        // one pop up per player, new alert for old player replaces.
        setOutOfBoundsAlerts(prev => [
          ...prev.filter(alert => alert.playerId !== message.playerId),
          { playerId: message.playerId, playerName: message.playerName },
        ]);
        break;
      case 'PLAYER_HIDDEN':
        setLocations(prev => {
          const next = { ...prev };
          delete next[message.playerId];
          return next;
        });
        break;
      case 'STORM_PLAN': {
        const { serverTime, ...plan } = message.data;
        setStorm({ plan, clockOffset: serverTime - Date.now() });
        break;
      }
    }
  });

  useEffect(() => {
    if (!roomCode || myId === null || !playerToken) return;
    let socket: WebSocket | null = null;
    let retries = 0;
    let timer: ReturnType<typeof setTimeout> | undefined;
    let disposed = false;
    const protocol = location.protocol === 'https:' ? 'wss' : 'ws';
    const url = `${protocol}://${location.host}/game/${roomCode}/${myId}?token=${encodeURIComponent(playerToken)}`;

    const connect = () => {
      setConnection(retries === 0 ? 'connecting' : 'reconnecting');
      socket = new WebSocket(url);
      socketRef.current = socket;
      socket.onopen = () => {
        // we may have missed updates before connecting or while disconnected
        void refreshRoom();
        retries = 0;
        setConnection('connected');
      };
      socket.onmessage = event => {
        try {
          onSocketMessage(JSON.parse(event.data) as SocketMessage);
        } catch {
          // ignore anything that isn't one of our JSON messages
        }
      };
      socket.onclose = () => {
        if (disposed) return;
        socketRef.current = null;
        if (retries >= RECONNECT_ATTEMPTS) {
          setConnection('disconnected');
          return;
        }
        setConnection('reconnecting');
        timer = setTimeout(connect, Math.min(1000 * 2 ** retries, 15_000));
        retries += 1;
      };
    };
    connect();

    return () => {
      disposed = true;
      clearTimeout(timer);
      socket?.close();
      socketRef.current = null;
    };
  }, [roomCode, myId, playerToken, connectAttempt]);

  // ---- location sharing ---------------------------------------------------------------------

  const publishLocation = useCallback((force = false) => {
    const coords = latestCoords.current;
    if (!coords || !room || myId === null) return;
    if (!force && Date.now() - lastSentAt.current < LOCATION_MIN_INTERVAL_MS) return;
    const sent = send({
      type: 'PLAYER_LOCATION',
      data: {
        playerId: myId,
        lat: coords.latitude,
        lng: coords.longitude,
        accuracy: coords.accuracy,
      },
    });
    if (sent) lastSentAt.current = Date.now();
  }, [room, myId, send]);

  const reportPosition = useCallback(
    (coords: GeolocationCoordinates) => {
      latestCoords.current = coords;
      publishLocation();
    },
    [publishLocation],
  );

  // Resend periodically so players who connect later or reconnect still see stationary players.
  // (an effect event, so room updates don't keep restarting the timer before it ever fires)
  const heartbeat = useEffectEvent(() => {
    publishLocation();
  });

  useEffect(() => {
    if (view !== 'game') return;
    const interval = setInterval(heartbeat, LOCATION_HEARTBEAT_MS);
    return () => clearInterval(interval);
  }, [view]);

  // ---- actions ------------------------------------------------------------------------------

  // `field` is where errors without a field of their own (e.g. network failures) are shown
  async function run(action: () => Promise<void>, field: api.ErrorField | null = null) {
    if (busy) return;
    setBusy(true);
    setFailure(null);
    try {
      await action();
    } catch (err) {
      showError(api.errorMessage(err), (err instanceof api.ApiError && err.field) || field);
    } finally {
      setBusy(false);
    }
  }

  function enterRoom(joined: Room, player: Player) {
    setRoom(joined);
    setMe(player);
    setLocations({});
    setBoundaryStatus({ zone: 'SAFE', revealed: false });
    setOutOfBoundsAlerts([]);
    setStorm(null);
    latestCoords.current = null;
    lastSentAt.current = 0;
    setView(joined.status === 'FINISHED' ? 'finished' : joined.status === 'IN_PROGRESS' ? 'game' : 'lobby');
  }

  // `newAccount` registers the username instead of signing in to it
  const createRoom = (password: string, newAccount: boolean, useAccount: boolean) =>
    run(async () => {
      const username = validateName(name);
      const host = useAccount ? await api.signInHost(username, password, newAccount) : null;
      const newRoom: Room = await api.createRoom(host?.id ?? null, username, deviceId() || newPlayerId());
      enterRoom(newRoom, newRoom.host);
      setPlayerToken(api.takePlayerToken());
    });

  const joinRoom = () =>
    run(async () => {
      const roomCodeInput = code.trim();
      if (!ROOM_CODE_PATTERN.test(roomCodeInput)) throw new api.ApiError('Room codes are 6 digits.', 'code');
      const playerName = validateName(name);
      let joined: { room: Room; player: Player };
      try {
        joined = await api.joinRoom(roomCodeInput, { id: deviceId(), name: playerName });
      } catch (error) {
        // A stored device ID may already be a member, but without its token it cannot be resumed.
        if (!(error instanceof api.ApiError) || error.status !== 401) throw error;
        joined = await api.joinRoom(roomCodeInput, { id: rotateDeviceId(), name: playerName });
      }
      enterRoom(joined.room, joined.player);
      setPlayerToken(api.takePlayerToken());
    });

  const saveSettings = (settings: GameSettings) =>
    run(async () => {
      if (!room || !me || !isHost) throw new api.ApiError('Only the host can change settings.');
      if (!playerToken) throw new api.ApiError('Player session expired. Please rejoin the room.');
      const updated = await api.updateSettings(room.roomCode, me.id, settings, playerToken);
      setRoom(prev => (prev?.roomCode === updated.roomCode ? updated : prev));
    }, 'settings');

  const transferHost = (targetPlayerId: number) => run(async () => {
    if (!room || !me || !isHost) throw new api.ApiError('Only the host can transfer host permissions.');
    if (!playerToken) throw new api.ApiError('Player session expired. Please rejoin the room.');
    const updated = await api.transferHost(room.roomCode, me.id, targetPlayerId, playerToken);
    setRoom(prev => prev?.roomCode === updated.roomCode ? updated : prev);
  });

  const createTeam = (rawName: string) => {
    const teamName = rawName.trim();
    if (!isHost) return showError('Only the host can create teams.');
    if (!teamName) return showError('Enter a team name.');
    if (!send({ type: 'CREATE_TEAM', data: { name: teamName } })) {
      showError('Not connected to the game server. Reconnect and try again.');
      return;
    }
    showError(null);
  };

  const assignTeam = (playerId: number, teamId: number) => {
    if (!isHost && (!me || playerId !== me.id || !room || !roomSettings(room).playersChooseTeams)) {
      return showError('You can only choose your own team when player team selection is enabled.');
    }
    if (!send({ type: 'JOIN_TEAM', data: { teamId, playerId } })) {
      showError('Not connected to the game server. Reconnect and try again.');
      return;
    }
    showError(null);
  };

  const startGame = () => {
    if (!isHost || !me || !room) return;
    showError(null);
    // The server authorizes the host and relays the canonical start message.
    if (!send({ type: 'GAME_START', from: me.id, settings: roomSettings(room) })) {
      showError('Not connected to the game server, so the other players would not be told. Try again in a moment.');
    }
  };

  const endGame = () => {
    if (!isHost) return;
    showError(null);
    if (!send({ type: 'END_GAME' })) showError('Not connected to the game server. Reconnect and try again.');
  };

  const leave = () => {
    // The server removes this player using the websocket session identity.
    if (myId !== null) send({ type: 'PLAYER_LEFT', playerId: myId });
    // a host leaving closes their room, so their sign-in on this browser isn't needed any more
    if (isHost && myId !== null) void api.signOutHost(myId);
    resetToHome();
  };

  // editing a field clears the error about it, so a fixed mistake doesn't keep showing
  const setName = (value: string) => {
    setNameValue(value);
    showError(null);
  };

  const setCode = (value: string) => {
    setCodeValue(value);
    showError(null);
  };

  const goToJoin = () => {
    showError(null);
    setView('join');
  };

  const goHome = () => {
    showError(null);
    setView('home');
  };

  const reconnect = () => setConnectAttempt(n => n + 1);
  // dismiss boundary alerts
  const dismissOutOfBoundsAlert = (playerId: number) =>
    setOutOfBoundsAlerts(prev => prev.filter(alert => alert.playerId !== playerId));

  const useUav = () => {
    const roomMe = room?.players.find(player => player.id === me?.id) ?? me;
    if (!room || !roomMe || !isPowerupAllowedForTeam(roomSettings(room), roomMe.teamId, 'UAV') || uavPending || uavAwaitingVisibility || Date.now() < uavActiveUntil || Date.now() < uavCooldownUntil) return;
    if (!send({ type: 'USE_POWERUP', data: { powerupType: 'UAV' } })) {
      showError('Not connected to the game server. Reconnect and try again.');
      return;
    }
    console.info('[powerup] Sent UAV request');
    setUavPending(true);
    showError(null);
  };

  const useSeekAndDestroy = (targetPlayerId: number) => {
    const roomMe = room?.players.find(player => player.id === me?.id) ?? me;
    if (!room || !roomMe || !room.players.some(player => player.id === targetPlayerId && player.id !== roomMe.id)
      || !isPowerupAllowedForTeam(roomSettings(room), roomMe.teamId, 'SeekAndDestroy')
      || seekAndDestroyPending || Date.now() < seekAndDestroyActiveUntil || Date.now() < seekAndDestroyCooldownUntil) return;
    if (!send({ type: 'USE_POWERUP', data: { powerupType: 'SeekAndDestroy', targetPlayerId } })) {
      showError('Not connected to the game server. Reconnect and try again.');
      return;
    }
    setSeekAndDestroyPending(true);
    setSeekAndDestroyTargetId(targetPlayerId);
    showError(null);
  };

  return {
    view,
    room,
    me,
    isHost,
    settings: room ? roomSettings(room) : null,
    name,
    setName,
    code,
    setCode,
    busy,
    error,
    errorField,
    connection,
    locations,
    boundaryStatus,
    outOfBoundsAlerts,
    dismissOutOfBoundsAlert,
    storm,
    createRoom,
    joinRoom,
    saveSettings,
    transferHost,
    createTeam,
    assignTeam,
    startGame,
    endGame,
    leave,
    goToJoin,
    goHome,
    reconnect,
    reportPosition,
    useUav,
    useSeekAndDestroy,
    seekAndDestroyCooldownUntil,
    seekAndDestroyCooldownStartedAt,
    seekAndDestroyActiveUntil,
    seekAndDestroyPending,
    uavCooldownUntil,
    uavPending,
    uavAwaitingVisibility,
    uavActiveUntil,
    uavCooldownStartedAt,
  };
}

export type GameSession = ReturnType<typeof useGameSession>;
