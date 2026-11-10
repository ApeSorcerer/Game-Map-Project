import { Component, lazy, Suspense, useEffect, type ReactNode } from 'react';

import { AppShell } from './components/AppShell';
import { AlertIcon, ExitIcon } from './components/icons';
import { Alert, AlertAction, AlertDescription, AlertTitle } from './components/ui/alert';
import { Button } from './components/ui/button';
import { Spinner } from './components/ui/spinner';
import HomeScreen from './screens/HomeScreen';
import JoinScreen from './screens/JoinScreen';
import LobbyScreen from './screens/LobbyScreen';
import { useGameSession } from './useGameSession';

// The map screen (and Leaflet with it) is its own chunk, so home, join and lobby load without it.
const loadActiveGame = () => import('./ActiveGame');
const ActiveGame = lazy(loadActiveGame);

function App() {
  const game = useGameSession();
  const { view, room, me, settings } = game;

  // a tab title per screen, so the room is findable among open tabs
  const roomCode = room?.roomCode;
  useEffect(() => {
    const titles = {
      restoring: 'Reconnecting…',
      home: null,
      join: 'Join a room',
      lobby: roomCode ? `Lobby · Room ${roomCode}` : null,
      game: roomCode ? `Live map · Room ${roomCode}` : null,
      finished: roomCode ? `Game over · Room ${roomCode}` : null,
    };
    const title = titles[view];
    document.title = title ? `${title} · Game Map` : 'Game Map';
  }, [view, roomCode]);

  // fetch the map chunk while people wait in the lobby, so starting the game doesn't stall;
  // if that fails, the game view retries and shows MapLoadError when it can't load either
  useEffect(() => {
    if (view === 'lobby') loadActiveGame().catch(() => {});
  }, [view]);

  // the map takes the whole screen
  if (view === 'game' && room && me && settings) {
    return (
      <MapLoadBoundary onLeave={game.leave}>
        <Suspense fallback={<MapLoading />}>
          <ActiveGame {...game} room={room} me={me} settings={settings} />
        </Suspense>
      </MapLoadBoundary>
    );
  }

  const inLobby = view === 'lobby' && room && me && settings;
  const finished = view === 'finished' && room;

  return (
    <AppShell
      actions={
        (inLobby || finished) && (
          <Button variant="ghost" size="sm" onClick={game.leave} className="-mr-2">
            <ExitIcon />
            Leave room
          </Button>
        )
      }
    >
      {view === 'restoring' && <Restoring />}
      {view === 'home' && <HomeScreen {...game} />}
      {view === 'join' && <JoinScreen {...game} />}
      {inLobby && <LobbyScreen {...game} room={room} me={me} settings={settings} />}
      {finished && (
        <div className="flex flex-1 flex-col items-center justify-center gap-4 p-6 text-center">
          <h1 className="font-display text-4xl font-extrabold text-ink">Game Over</h1>
          <p className="text-ink-2">The host ended the game.</p>
          <Button onClick={game.leave}><ExitIcon />Leave room</Button>
        </div>
      )}
    </AppShell>
  );
}

function Restoring() {
  return (
    <div className="flex flex-1 flex-col items-center justify-center gap-4 pb-16 text-center">
      <Spinner size="lg" className="text-flag" />
      <div className="flex flex-col gap-1">
        <p role="status" className="font-display text-2xl font-extrabold font-stretch-semi-expanded text-ink">
          Reconnecting to your room…
        </p>
        <p className="text-ink-3">Checking that the room is still open.</p>
      </div>
    </div>
  );
}

/** The map's empty background while its chunk downloads (normally already prefetched in the lobby). */
function MapLoading() {
  return (
    <div className="flex h-dvh w-full items-center justify-center bg-sunken">
      <Spinner size="lg" label="Loading the map…" className="text-flag" />
    </div>
  );
}

/** Catches a map chunk that failed to download (offline, or a deploy replaced it) instead of a blank page. */
class MapLoadBoundary extends Component<{ onLeave: () => void; children: ReactNode }, { failed: boolean }> {
  state = { failed: false };

  static getDerivedStateFromError() {
    return { failed: true };
  }

  render() {
    if (!this.state.failed) return this.props.children;
    return (
      <div className="flex h-dvh w-full items-center justify-center bg-paper p-4">
        <Alert variant="error" className="max-w-md">
          <AlertIcon />
          <AlertTitle>Couldn't load the map</AlertTitle>
          <AlertDescription>Check your connection and reload. You'll rejoin the game.</AlertDescription>
          <AlertAction>
            <Button size="sm" onClick={() => window.location.reload()}>
              Reload
            </Button>
            <Button variant="secondary" size="sm" onClick={this.props.onLeave}>
              <ExitIcon />
              Leave game
            </Button>
          </AlertAction>
        </Alert>
      </div>
    );
  }
}

export default App;
