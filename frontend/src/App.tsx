import { useEffect } from 'react';

import ActiveGame from './ActiveGame';
import { AppShell } from './components/AppShell';
import { Button, ExitIcon, Spinner } from './components/ui';
import HomeScreen from './screens/HomeScreen';
import JoinScreen from './screens/JoinScreen';
import LobbyScreen from './screens/LobbyScreen';
import { useGameSession } from './useGameSession';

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
    };
    const title = titles[view];
    document.title = title ? `${title} · Game Map` : 'Game Map';
  }, [view, roomCode]);

  // the map takes the whole screen
  if (view === 'game' && room && me && settings) {
    return <ActiveGame {...game} room={room} me={me} settings={settings} />;
  }

  const inLobby = view === 'lobby' && room && me && settings;

  return (
    <AppShell
      actions={
        inLobby && (
          <Button variant="ghost" size="sm" icon={<ExitIcon />} onClick={game.leave} className="-mr-2">
            Leave room
          </Button>
        )
      }
    >
      {view === 'restoring' && <Restoring />}
      {view === 'home' && <HomeScreen {...game} />}
      {view === 'join' && <JoinScreen {...game} />}
      {inLobby && <LobbyScreen {...game} room={room} me={me} settings={settings} />}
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

export default App;
