import { useEffect, useRef } from 'react';

import { AlertIcon, ArrowLeftIcon } from '../components/icons';
import { RoomCodeInput } from '../components/RoomCodeInput';
import { TextField } from '../components/TextField';
import { Alert, AlertDescription } from '../components/ui/alert';
import { Button } from '../components/ui/button';
import { Card } from '../components/ui/card';
import type { GameSession } from '../useGameSession';

type Props = Pick<
  GameSession,
  'name' | 'setName' | 'code' | 'setCode' | 'joinRoom' | 'goHome' | 'busy' | 'error' | 'errorField'
>;

export default function JoinScreen({ name, setName, code, setCode, joinRoom, goHome, busy, error, errorField }: Props) {
  const codeRef = useRef<HTMLInputElement>(null);
  const nameRef = useRef<HTMLInputElement>(null);
  const codeError = errorField === 'code' ? error : null;
  const nameError = errorField === 'name' ? error : null;

  // put the cursor where the fix goes
  useEffect(() => {
    if (codeError) codeRef.current?.focus();
    else if (nameError) nameRef.current?.focus();
  }, [codeError, nameError]);

  return (
    <div className="mx-auto flex w-full max-w-md flex-1 flex-col gap-6 md:justify-center md:pb-16">
      <div className="flex flex-col gap-2">
        <h2 className="font-display text-3xl leading-tight font-extrabold tracking-[-0.02em] font-stretch-semi-expanded text-ink sm:text-4xl">
          Join a room
        </h2>
        <p className="text-lg text-ink-2">Enter the 6-digit code from the host, or open the link they shared.</p>
      </div>

      <Card asChild size="lg" className="gap-5">
        <form
          onSubmit={event => {
            event.preventDefault();
            void joinRoom();
          }}
        >
          <RoomCodeInput
            ref={codeRef}
            label="Room code"
            value={code}
            // codes are 6 digits; drop anything else people paste in
            onChange={value => setCode(value.replace(/\D/g, '').slice(0, 6))}
            autoComplete="off"
            placeholder="123456"
            // straight to the code, unless a shared link already filled it in
            autoFocus={code.length === 0}
            // the username comes next; Enter only submits once it's filled in
            enterKeyHint={name.trim() ? 'go' : 'next'}
            onComplete={() => {
              if (!name.trim()) nameRef.current?.focus();
            }}
            onKeyDown={event => {
              if (event.key === 'Enter' && !name.trim()) {
                event.preventDefault();
                nameRef.current?.focus();
              }
            }}
            required
            error={codeError}
          />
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

          {error && !codeError && !nameError && (
            <Alert variant="error">
              <AlertIcon />
              <AlertDescription>{error}</AlertDescription>
            </Alert>
          )}

          <div className="flex gap-2.5 pt-1">
            <Button variant="ghost" size="lg" onClick={goHome} disabled={busy} className="-ml-2 px-4">
              <ArrowLeftIcon />
              Back
            </Button>
            <Button type="submit" size="lg" className="flex-1" disabled={busy} loading={busy}>
              {busy ? 'Joining…' : 'Join'}
            </Button>
          </div>
        </form>
      </Card>
    </div>
  );
}
