import { useId, useState } from 'react';

import { errorMessage } from '../api';
import { TextField } from './TextField';
import { Button } from './ui/button';
import { Card, CardEyebrow, CardHeader, CardTitle } from './ui/card';

type Props = {
  /** The host account's username; only the password is asked for. */
  username: string;
  onSignIn: (password: string) => Promise<void>;
};

/** Shown in the lobby when the host isn't signed in on this browser, so their saved presets can't load. */
export function HostSignInCard({ username, onSignIn }: Props) {
  const titleId = useId();
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [signingIn, setSigningIn] = useState(false);

  return (
    <Card asChild>
      <form
        aria-labelledby={titleId}
        onSubmit={async event => {
          event.preventDefault();
          if (signingIn) return;
          setSigningIn(true);
          setError(null);
          try {
            await onSignIn(password);
          } catch (signInError) {
            setError(errorMessage(signInError));
          } finally {
            setSigningIn(false);
          }
        }}
      >
        <CardHeader>
          <CardEyebrow>Host</CardEyebrow>
          <CardTitle asChild>
            <h3 id={titleId}>Your saved presets</h3>
          </CardTitle>
        </CardHeader>
        <p className="text-ink-2">
          You aren’t signed in on this device. Enter the password for <strong className="[overflow-wrap:anywhere]">{username}</strong> to
          use and save your presets.
        </p>
        {/* lets password managers match the password to the account */}
        <input type="text" name="username" autoComplete="username" value={username} readOnly hidden />
        <div className="flex flex-col gap-3 sm:flex-row sm:items-start">
          <TextField
            type="password"
            label="Host password"
            className="flex-1"
            value={password}
            autoComplete="current-password"
            required
            disabled={signingIn}
            error={error}
            onChange={event => {
              setPassword(event.target.value);
              setError(null);
            }}
          />
          <Button type="submit" variant="secondary" className="sm:mt-7" loading={signingIn}>
            Sign in
          </Button>
        </div>
      </form>
    </Card>
  );
}
