import { useEffect, useRef, useState } from 'react';

import { MAX_PASSWORD_LENGTH } from '../api';
import { CourseMap } from '../components/CourseMap';
import { AlertIcon } from '../components/icons';
import { TextField } from '../components/TextField';
import { Alert, AlertDescription } from '../components/ui/alert';
import { Button } from '../components/ui/button';
import type { GameSession } from '../useGameSession';

type Props = Pick<GameSession, 'name' | 'setName' | 'createRoom' | 'goToJoin' | 'busy' | 'error' | 'errorField'>;

export default function HomeScreen({ name, setName, createRoom, goToJoin, busy, error, errorField }: Props) {
  const nameRef = useRef<HTMLInputElement>(null);
  const passwordRef = useRef<HTMLInputElement>(null);
  const nameError = errorField === 'name' ? error : null;
  // only hosts need a password; players joining a room never see it used
  const [password, setPassword] = useState('');
  const [newAccount, setNewAccount] = useState(false);
  const [useAccount, setUseAccount] = useState(false);
  // a password error is about the password that was sent, so it goes away once that's edited
  const [submittedPassword, setSubmittedPassword] = useState<string | null>(null);
  const passwordError = errorField === 'password' && password === submittedPassword ? error : null;

  // put the cursor where the fix goes
  useEffect(() => {
    if (nameError) nameRef.current?.focus();
  }, [nameError]);
  useEffect(() => {
    if (passwordError) passwordRef.current?.select();
  }, [passwordError]);

  return (
    <div className="grid flex-1 content-start gap-7 md:grid-cols-[minmax(0,25rem)_minmax(0,1fr)] md:content-center md:items-center md:gap-14 lg:gap-24">
      <div className="flex flex-col gap-7">
        <div className="flex flex-col gap-3">
          <h2 className="font-display text-[2.375rem] leading-[1.02] font-extrabold tracking-[-0.025em] font-stretch-semi-expanded text-ink sm:text-5xl">
            Everyone on one map.
          </h2>
          <p className="text-lg text-ink-2">See your friends move on a live map. Players need no account, just a 6-digit room code.</p>
        </div>

        <form
          className="flex flex-col gap-5"
          onSubmit={event => {
            event.preventDefault();
            setSubmittedPassword(password);
            void createRoom(password, newAccount, useAccount);
          }}
        >
          <label className="flex items-center gap-2 text-sm font-semibold text-ink-2">
            <input type="checkbox" checked={useAccount} onChange={event => setUseAccount(event.target.checked)} />
            Sign in to save and reuse presets (optional)
          </label>
          <TextField
            ref={nameRef}
            label="Username"
            hint="Shown next to your dot on the map."
            value={name}
            onChange={e => setName(e.target.value)}
            maxLength={24}
            autoComplete="username"
            autoCapitalize="words"
            spellCheck={false}
            enterKeyHint="go"
            required
            error={nameError}
          />

          {useAccount && <TextField
            ref={passwordRef}
            type="password"
            label="Host password"
            hint={newAccount
              ? 'At least 8 characters. It keeps your saved presets yours.'
              : 'Only needed to create a room. Joining one doesn’t need it.'}
            value={password}
            onChange={e => setPassword(e.target.value)}
            maxLength={MAX_PASSWORD_LENGTH}
            autoComplete={newAccount ? 'new-password' : 'current-password'}
            enterKeyHint="go"
            required
            error={passwordError}
          />}

          {error && errorField !== 'name' && errorField !== 'password' && (
            <Alert variant="error">
              <AlertIcon />
              <AlertDescription>{error}</AlertDescription>
            </Alert>
          )}

          <div className="flex flex-col gap-2.5">
            <Button type="submit" size="lg" className="w-full" disabled={busy} loading={busy}>
              {busy ? 'Creating…' : newAccount ? 'Create account and room' : 'Create room'}
            </Button>
            <Button variant="secondary" size="lg" className="w-full" onClick={goToJoin} disabled={busy}>
              Join room
            </Button>
            {useAccount && <Button type="button" variant="link" size="sm" className="self-center" disabled={busy}
              onClick={() => setNewAccount(value => !value)}>
              {newAccount ? 'Have a host account? Sign in' : 'First time hosting? Create an account'}
            </Button>}
          </div>
        </form>
      </div>

      <CourseMap className="md:self-center" />
    </div>
  );
}
