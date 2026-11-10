import { useEffect, useState } from 'react';

import { previewStorm } from '../api';
import type { GameBoundary, StormPreview } from '../types';

// wait for typing to settle before asking the server
const DELAY_MS = 300;
// after a failed request, ask again this much later
const RETRY_MS = 3000;

/**
 * The server's estimate for these storm settings, or null until there is one for this play area. While the
 * shrink count or radius changes, the last answer for the same area stays, so the lobby doesn't flicker.
 */
export function useStormPreview(boundary: GameBoundary | null, phases: number, finalRadiusMeters: number): StormPreview | null {
  // by value: lobby updates bring a new but equal boundary object, which needs no new answer
  const area = boundary ? JSON.stringify(boundary) : null;
  const [answer, setAnswer] = useState<{ area: string; preview: StormPreview } | null>(null);
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    if (!area) return;
    const controller = new AbortController();
    let retry: ReturnType<typeof setTimeout> | undefined;
    const timer = setTimeout(() => {
      previewStorm(JSON.parse(area) as GameBoundary, phases, finalRadiusMeters, controller.signal)
        .then(preview => setAnswer({ area, preview }))
        .catch(() => {
          if (controller.signal.aborted) return;
          retry = setTimeout(() => setAttempt(n => n + 1), RETRY_MS);
        });
    }, DELAY_MS);
    return () => {
      clearTimeout(timer);
      clearTimeout(retry);
      controller.abort();
    };
  }, [area, phases, finalRadiusMeters, attempt]);
  // the largest radius belongs to the play area it was worked out for
  return answer?.area === area ? answer.preview : null;
}
