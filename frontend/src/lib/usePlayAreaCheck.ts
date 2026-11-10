import { useEffect, useState } from 'react';

import { checkPlayArea } from '../api';
import type { GameBoundary } from '../types';

// arrow-key nudges come quickly; ask once they pause
const DELAY_MS = 100;

/**
 * Asks the server what's wrong with a play area, if anything. `checked` is false until the answer for this
 * exact shape is in. If the server can't be reached the shape counts as fine: saving checks it again.
 */
export function usePlayAreaCheck(boundary: GameBoundary | null): { problem: string | null; checked: boolean } {
  const [answer, setAnswer] = useState<{ boundary: GameBoundary; problem: string | null } | null>(null);
  useEffect(() => {
    if (!boundary) return;
    const controller = new AbortController();
    const timer = setTimeout(() => {
      checkPlayArea(boundary, controller.signal)
        .then(problem => setAnswer({ boundary, problem }))
        .catch(() => {
          if (!controller.signal.aborted) setAnswer({ boundary, problem: null });
        });
    }, DELAY_MS);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [boundary]);
  const current = boundary && answer?.boundary === boundary ? answer : null;
  return { problem: current?.problem ?? null, checked: current !== null };
}
