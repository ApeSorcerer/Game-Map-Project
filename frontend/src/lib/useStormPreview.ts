import { useEffect, useState } from 'react';

import { previewStorm } from '../api';
import type { GameBoundary, StormPreview } from '../types';

// wait for typing to settle before asking the server
const DELAY_MS = 300;

/**
 * The server's estimate for these storm settings, or null before the first answer and when there's no
 * play area. While a newer answer is on its way the last one stays, so the lobby doesn't flicker; a
 * failed request keeps it too (saving checks everything again anyway).
 */
export function useStormPreview(boundary: GameBoundary | null, phases: number, finalRadiusMeters: number): StormPreview | null {
  const [answer, setAnswer] = useState<{ boundary: GameBoundary; preview: StormPreview } | null>(null);
  useEffect(() => {
    if (!boundary) return;
    const controller = new AbortController();
    const timer = setTimeout(() => {
      previewStorm(boundary, phases, finalRadiusMeters, controller.signal)
        .then(preview => setAnswer({ boundary, preview }))
        .catch(() => {});
    }, DELAY_MS);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [boundary, phases, finalRadiusMeters]);
  // an answer about a play area that has since been removed is no answer
  return boundary && answer ? answer.preview : null;
}
