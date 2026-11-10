import { useEffect, useState } from 'react';

import { checkPlayArea } from '../api';
import type { GameBoundary } from '../types';

// arrow-key nudges come quickly; ask once they pause
const DELAY_MS = 100;
// after a failed request, ask again this much later
const RETRY_MS = 3000;

export type PlayAreaCheck =
  | { state: 'checking' }
  // the server's verdict: null when the shape will save
  | { state: 'checked'; problem: string | null }
  // the server couldn't be asked; it is asked again shortly
  | { state: 'unavailable' };

/** Asks the server what's wrong with a play area, if anything, for the shape as it is now. */
export function usePlayAreaCheck(boundary: GameBoundary | null): PlayAreaCheck {
  const [answer, setAnswer] = useState<{ boundary: GameBoundary; check: PlayAreaCheck } | null>(null);
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    if (!boundary) return;
    const controller = new AbortController();
    let retry: ReturnType<typeof setTimeout> | undefined;
    const timer = setTimeout(() => {
      checkPlayArea(boundary, controller.signal)
        .then(problem => setAnswer({ boundary, check: { state: 'checked', problem } }))
        .catch(() => {
          if (controller.signal.aborted) return;
          setAnswer({ boundary, check: { state: 'unavailable' } });
          retry = setTimeout(() => setAttempt(n => n + 1), RETRY_MS);
        });
    }, DELAY_MS);
    return () => {
      clearTimeout(timer);
      clearTimeout(retry);
      controller.abort();
    };
  }, [boundary, attempt]);
  return answer && answer.boundary === boundary ? answer.check : { state: 'checking' };
}
