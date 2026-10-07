import { useEffect, useRef } from 'react';

import { CourseMap } from '../components/CourseMap';
import { AlertIcon } from '../components/icons';
import { TextField } from '../components/TextField';
import { Alert, AlertDescription } from '../components/ui/alert';
import { Button } from '../components/ui/button';
import type { GameSession } from '../useGameSession';

type Props = Pick<GameSession, 'name' | 'setName' | 'createRoom' | 'goToJoin' | 'busy' | 'error' | 'errorField'>;

export default function HomeScreen({ name, setName, createRoom, goToJoin, busy, error, errorField }: Props) {
  const nameRef = useRef<HTMLInputElement>(null);
  const nameError = errorField === 'name' ? error : null;

  // put the cursor where the fix goes
  useEffect(() => {
    if (nameError) nameRef.current?.focus();
  }, [nameError]);

  return (
    <div className="grid flex-1 content-start gap-7 md:grid-cols-[minmax(0,25rem)_minmax(0,1fr)] md:content-center md:items-center md:gap-14 lg:gap-24">
      <div className="flex flex-col gap-7">
        <div className="flex flex-col gap-3">
          <h2 className="font-display text-[2.375rem] leading-[1.02] font-extrabold tracking-[-0.025em] font-stretch-semi-expanded text-ink sm:text-5xl">
            Everyone on one map.
          </h2>
          <p className="text-lg text-ink-2">See your friends move on a live map. No accounts, just a 6-digit room code.</p>
        </div>

        <form
          className="flex flex-col gap-5"
          onSubmit={event => {
            event.preventDefault();
            void createRoom();
          }}
        >
          <TextField
            ref={nameRef}
            label="Username"
            hint="Shown next to your dot on the map."
            value={name}
            onChange={e => setName(e.target.value)}
            maxLength={24}
            autoComplete="nickname"
            autoCapitalize="words"
            spellCheck={false}
            enterKeyHint="go"
            required
            error={nameError}
          />

          {error && !nameError && (
            <Alert variant="error">
              <AlertIcon />
              <AlertDescription>{error}</AlertDescription>
            </Alert>
          )}

          <div className="flex flex-col gap-2.5">
            <Button type="submit" size="lg" className="w-full" disabled={busy} loading={busy}>
              {busy ? 'Creating…' : 'Create room'}
            </Button>
            <Button variant="secondary" size="lg" className="w-full" onClick={goToJoin} disabled={busy}>
              Join room
            </Button>
          </div>
        </form>
      </div>

      <CourseMap className="md:self-center" />
    </div>
  );
}
