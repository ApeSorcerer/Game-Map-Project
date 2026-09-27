import { useState } from 'react';
import type { Room } from './types';

function App() {
  // room  were currently in
  const [room, setRoom] = useState<Room | null>(null);
  // which screen is showing changed by buttons
  const [view, setView] = useState<'home' | 'join' | 'room'>('home');
  // Join screen textboxs holding entered values
  const [codeInput, setCodeInput] = useState('');
  const [nameInput, setNameInput] = useState('');

  const [locationVisibility, setLocationVisibility] = useState('EXACT');
  const [playerLimit, setPlayerLimit] = useState(10);

  // CREATE NEW ROOM (default values from backend e.g., player = 'hostguy')
  function createRoom() {
    // POSTs to backend which creates a room and sends it back.
    fetch('http://localhost:8081/rooms', {
      method: 'POST',
    })
    .then(response => response.json()) //parses room object
    .then(data => {
      console.log(data);
      setRoom(data); // stores the room
      setView('room'); // moves to room screen
    })
    .catch(error => console.error('Create failed:', error));
  }

  // Moves to join screen
  function joinRoom() {
    setView('join');
  }

  // Submits join.  Join screen -> room screen.
  // builds a player from the entered name and sends it to rooms /join endpoint
  function submitJoin() {
    const player = {
      id: Date.now(), // TODO: temp id, replace with real later
      name: nameInput,
    };

    // join code goes in URL, POSTs to /{roomCode}/join
    fetch(`http://localhost:8081/rooms/${codeInput}/join`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(player), // player in body as JSON
    })
    .then(response => response.json()) //updated room
    .then(data => {
      console.log(data);
      setRoom(data); // fresh room data (new player)
      setView('room');
    })
    .catch(error => console.error('Join failed:', error));
  }

  // saves settings by sending them to endpoint
  function saveSettings() {
    const settings = {
      locationVisibility: locationVisibility,
      playerLimit: playerLimit,
    };

    fetch(`http://localhost:8081/rooms/${room?.roomCode}/settings`, {
      method: 'PUT',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(settings),
    })
        .then(response => response.json())
        .then(data => {
          console.log(data);
          setRoom(data);
        })
        .catch(error => console.error('Settings update failed:', error));
  }

  return (
    <div>
      <h1>Game Map</h1>
      {/* Home: choose create or join*/}
      {view === 'home' && (
        <div>
          <button onClick={createRoom}>Create Room</button>
          <button onClick={joinRoom}>Join Room</button>
        </div>
      )}

      {/*Join: enter room code and username then submit*/}
      {view === 'join' &&(
        <div>
          <input
            value={codeInput}
            onChange={e => setCodeInput(e.target.value)}
            placeholder="Room code" 
          />
          <input
            value={nameInput}
            onChange={e => setNameInput(e.target.value)}
            placeholder="username" 
          />
          {/* TODO: make both fields required*/}
          <button onClick={submitJoin}>Join</button>
          <button onClick={() => setView('home')}>Back</button>
        </div>
      )}

      {/* Shows code and everyone whos join*/}
      {view === 'room' && room !== null && (
         <div>
          <h2>Room {room.roomCode}</h2>
          <h3>Players:</h3>
          <ul>
            {room.players.map(player => (
              <li key={player.id}>{player.name}</li>
            ))}
          </ul>

           {/* -----------  Settings box ------------*/}
           <h3>Game Settings</h3>
           <label>
             Location visibility:
             <select
                 value={locationVisibility}
                 onChange={e => setLocationVisibility(e.target.value)}
             >
               <option value="EXACT">Exact</option>
               <option value="VICINITY">Vicinity</option>
               <option value="TEAM_ONLY">Team only</option>
             </select>
           </label>

           <br />

           <label>
             Player limit:
             <input
                 type="number"
                 min="2"
                 max="50"
                 value={playerLimit}
                 onChange={e => setPlayerLimit(Number(e.target.value))}
             />
           </label>

           <br />

           <button onClick={saveSettings}>
             Save Settings
           </button>

         </div>
        )}
    </div>
  );
}

export default App;

