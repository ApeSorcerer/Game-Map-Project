import { offsetPoint } from './boundary';
import { STORM_PACES, type StormPace, type StormPlan, type StormZone } from '../types';

export type StormNow = {
  zone: StormZone;
  next: StormZone | null;
  shrinking: boolean;
  endsAt: number | null;
};

function between(from: StormZone, to: StormZone, t: number): StormZone {
  return {
    center: {
      lat: from.center.lat + (to.center.lat - from.center.lat) * t,
      lng: from.center.lng + (to.center.lng - from.center.lng) * t,
    },
    radiusMeters: from.radiusMeters + (to.radiusMeters - from.radiusMeters) * t,
  };
}

export function stormAt(plan: StormPlan, now: number): StormNow {
  const { zones, shrinkMillis, holdMillis } = plan;
  const last = zones.length - 1;
  let start = plan.startedAt + plan.graceMillis;
  if (now < start) return { zone: zones[0], next: zones[1] ?? null, shrinking: false, endsAt: start };
  for (let k = 1; k <= last; k++) {
    const end = start + shrinkMillis;
    if (now < end) {
      return { zone: between(zones[k - 1], zones[k], (now - start) / shrinkMillis), next: zones[k], shrinking: true, endsAt: end };
    }
    if (k === last) break;
    start = end + holdMillis;
    if (now < start) return { zone: zones[k], next: zones[k + 1], shrinking: false, endsAt: start };
  }
  return { zone: zones[last], next: null, shrinking: false, endsAt: null };
}

export function zoneRing(zone: StormZone, steps = 96): [number, number][] {
  const ring: [number, number][] = [];
  for (let i = 0; i < steps; i++) {
    const a = (2 * Math.PI * i) / steps;
    const p = offsetPoint(zone.center, zone.radiusMeters * Math.cos(a), zone.radiusMeters * Math.sin(a));
    ring.push([p.lat, p.lng]);
  }
  return ring;
}

export function stormLength(pace: StormPace, phases: number): string {
  const { graceSeconds, holdSeconds, shrinkSeconds } = STORM_PACES[pace];
  const seconds = graceSeconds + phases * shrinkSeconds + (phases - 1) * holdSeconds;
  return seconds < 90 ? `${seconds} s` : `${Math.round(seconds / 60)} min`;
}

export function formatClock(seconds: number): string {
  const s = Math.max(0, Math.ceil(seconds));
  return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
}
