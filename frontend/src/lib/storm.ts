import type L from 'leaflet';

import { METERS_PER_DEGREE_LAT, offsetPoint } from './boundary';
import {
  STORM_FINAL_RADIUS_MAX,
  STORM_PACES,
  type GameBoundary,
  type GameSettings,
  type GeoPoint,
  type StormCircle,
  type StormPace,
  type StormSegment,
  type StormTiming,
} from '../types';

// ---- geometry ---------------------------------------------------------------------------------
// Play areas are at most about 10 km across, so a flat projection around a nearby point is plenty.

type Local = { x: number; y: number };

// metres east (x) and north (y) of `origin`
function toLocal(origin: GeoPoint, p: GeoPoint): Local {
  const metersPerDegreeLng = METERS_PER_DEGREE_LAT * Math.cos((origin.lat * Math.PI) / 180);
  return { x: (p.lng - origin.lng) * metersPerDegreeLng, y: (p.lat - origin.lat) * METERS_PER_DEGREE_LAT };
}

export function distanceMeters(a: GeoPoint, b: GeoPoint): number {
  const { x, y } = toLocal(a, b);
  return Math.hypot(x, y);
}

// compass bearing in degrees (0 = north, 90 = east) of a local offset
function bearingOf({ x, y }: Local): number {
  return ((Math.atan2(x, y) * 180) / Math.PI + 360) % 360;
}

const COMPASS = ['N', 'NE', 'E', 'SE', 'S', 'SW', 'W', 'NW'] as const;
export type CompassPoint = (typeof COMPASS)[number];

export function compassPoint(bearing: number): CompassPoint {
  return COMPASS[Math.round(bearing / 45) % 8];
}

// nearest point to the origin on the segment a–b
function nearestOnSegment(a: Local, b: Local): Local {
  const dx = b.x - a.x;
  const dy = b.y - a.y;
  const lengthSq = dx * dx + dy * dy;
  const t = lengthSq === 0 ? 0 : Math.min(1, Math.max(0, -(a.x * dx + a.y * dy) / lengthSq));
  return { x: a.x + t * dx, y: a.y + t * dy };
}

// even-odd ray cast from the origin
function containsOrigin(ring: Local[]): boolean {
  let inside = false;
  for (let i = 0, j = ring.length - 1; i < ring.length; j = i++) {
    const a = ring[i];
    const b = ring[j];
    if (a.y > 0 !== b.y > 0 && 0 < ((b.x - a.x) * -a.y) / (b.y - a.y) + a.x) inside = !inside;
  }
  return inside;
}

// How far `at` is outside a shape (negative inside), and the bearing to where it gets back in.
type Outside = { meters: number; bearing: number };

function outsideCircle(at: GeoPoint, circle: StormCircle): Outside {
  const centre = toLocal(at, circle.center);
  return { meters: Math.hypot(centre.x, centre.y) - circle.radiusMeters, bearing: bearingOf(centre) };
}

function outsideBoundary(at: GeoPoint, boundary: GameBoundary): Outside {
  if (boundary.type === 'CIRCLE') return outsideCircle(at, boundary);
  const ring = boundary.points.map(p => toLocal(at, p));
  let nearest: Local = ring[0];
  let distance = Infinity;
  for (let i = 0; i < ring.length; i++) {
    const q = nearestOnSegment(ring[i], ring[(i + 1) % ring.length]);
    const d = Math.hypot(q.x, q.y);
    if (d < distance) {
      distance = d;
      nearest = q;
    }
  }
  return { meters: containsOrigin(ring) ? -distance : distance, bearing: bearingOf(nearest) };
}

// ---- the zone over time -----------------------------------------------------------------------

// Where the zone is at `nowServerMs`: from `from` to `to` linearly over the segment, held at either end.
export function zoneAt(segment: StormSegment, nowServerMs: number): StormCircle {
  const { from, to, startsAt, endsAt } = segment;
  const t = endsAt > startsAt ? Math.min(1, Math.max(0, (nowServerMs - startsAt) / (endsAt - startsAt))) : 1;
  const mix = (a: number, b: number) => a + (b - a) * t;
  return {
    center: { lat: mix(from.center.lat, to.center.lat), lng: mix(from.center.lng, to.center.lng) },
    radiusMeters: mix(from.radiusMeters, to.radiusMeters),
  };
}

export const isAnimating = (segment: StormSegment) => segment.kind === 'SHRINK' || segment.kind === 'MOVE';

// within a metre: close enough that a dashed outline on top would only be noise
export function sameCircle(a: StormCircle, b: StormCircle): boolean {
  return Math.abs(a.radiusMeters - b.radiusMeters) < 1 && distanceMeters(a.center, b.center) < 1;
}

// GPS is forgiving up to this much, so a wobbly fix at the edge doesn't count as in the storm
const MAX_TOLERANCE_M = 50;

export type StormStatus = {
  // outside the host's play area, not just outside the current zone
  outsidePlayArea: boolean;
  metersToSafety: number;
  bearing: number;
  heading: CompassPoint;
};

// Whether a fix is in the storm: outside the play area or outside the zone, by more than its accuracy
// (at most 50 m). Null when safe. The way back points at whichever is further away.
export function stormStatus(
  at: GeoPoint,
  accuracy: number,
  zone: StormCircle,
  boundary: GameBoundary | null,
): StormStatus | null {
  const tolerance = Math.min(accuracy, MAX_TOLERANCE_M);
  const fromZone = outsideCircle(at, zone);
  const fromArea = boundary ? outsideBoundary(at, boundary) : null;
  const outsidePlayArea = fromArea !== null && fromArea.meters > tolerance;
  if (fromZone.meters <= tolerance && !outsidePlayArea) return null;
  const worst = fromArea && fromArea.meters > fromZone.meters ? fromArea : fromZone;
  return { outsidePlayArea, metersToSafety: worst.meters, bearing: worst.bearing, heading: compassPoint(worst.bearing) };
}

// ---- drawing ----------------------------------------------------------------------------------

const ZONE_EDGE_POINTS = 96;
// Leaflet clamps latitude to what Web Mercator can show, so this covers the whole map
const WORLD: L.LatLngTuple[] = [
  [-90, -180],
  [-90, 180],
  [90, 180],
  [90, -180],
];

export function circleLatLngs({ center, radiusMeters }: StormCircle): L.LatLngTuple[] {
  const points: L.LatLngTuple[] = [];
  for (let i = 0; i < ZONE_EDGE_POINTS; i++) {
    const radians = (2 * Math.PI * i) / ZONE_EDGE_POINTS;
    const p = offsetPoint(center, radiusMeters * Math.cos(radians), radiusMeters * Math.sin(radians));
    points.push([p.lat, p.lng]);
  }
  return points;
}

function boundaryLatLngs(boundary: GameBoundary): L.LatLngTuple[] {
  return boundary.type === 'CIRCLE'
    ? circleLatLngs({ center: boundary.center, radiusMeters: boundary.radiusMeters })
    : boundary.points.map(p => [p.lat, p.lng] as L.LatLngTuple);
}

// which side of the line a -> b point p is on: positive left, negative right
function side(a: L.LatLngTuple, b: L.LatLngTuple, p: L.LatLngTuple): number {
  return (b[1] - a[1]) * (p[0] - a[0]) - (b[0] - a[0]) * (p[1] - a[1]);
}

// Sutherland–Hodgman: the part of `subject` (any simple polygon) inside the convex polygon `clip`
function clipToConvex(subject: L.LatLngTuple[], clip: L.LatLngTuple[]): L.LatLngTuple[] {
  // the centre of a convex polygon is inside it, so its side of any edge is the inside
  const centre: L.LatLngTuple = [
    clip.reduce((sum, p) => sum + p[0], 0) / clip.length,
    clip.reduce((sum, p) => sum + p[1], 0) / clip.length,
  ];
  const sign = side(clip[0], clip[1], centre) >= 0 ? 1 : -1;
  let output = subject;
  for (let i = 0; i < clip.length && output.length > 0; i++) {
    const a = clip[i];
    const b = clip[(i + 1) % clip.length];
    const input = output;
    output = [];
    for (let j = 0; j < input.length; j++) {
      const p = input[j];
      const q = input[(j + 1) % input.length];
      const sp = sign * side(a, b, p);
      const sq = sign * side(a, b, q);
      if (sp >= 0) output.push(p);
      if ((sp >= 0) !== (sq >= 0)) {
        const t = sp / (sp - sq);
        output.push([p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t]);
      }
    }
  }
  return output;
}

// Whether a polygon turns the same way at every corner. Clipping a concave one can leave zero-width
// bridges between the pieces, which are invisible when filled but show when stroked.
function isConvex(points: L.LatLngTuple[]): boolean {
  let turn = 0;
  for (let i = 0; i < points.length; i++) {
    const s = side(points[i], points[(i + 1) % points.length], points[(i + 2) % points.length]);
    if (s === 0) continue;
    if (turn !== 0 && Math.sign(s) !== turn) return false;
    turn = Math.sign(s);
  }
  return true;
}

/** Whether the storm mask's edge can be stroked without stray lines (see isConvex). */
export function canStrokeStormMask(boundary: GameBoundary | null): boolean {
  return !boundary || isConvex(boundaryLatLngs(boundary));
}

// Rings for an L.polygon covering the world with the safe area cut out of it: the storm.
// The safe area is the play area and the zone together, so ground outside a square play area but
// inside the first (enclosing) circle is tinted too.
export function stormMaskLatLngs(zone: StormCircle, boundary: GameBoundary | null): L.LatLngTuple[][] {
  const circle = circleLatLngs(zone);
  if (!boundary) return [WORLD, circle];
  const safe = clipToConvex(boundaryLatLngs(boundary), circle);
  return safe.length >= 3 ? [WORLD, safe] : [WORLD];
}

// ---- settings ---------------------------------------------------------------------------------

export function stormTimingOf(settings: GameSettings): StormTiming {
  const { stormGraceSeconds, stormHoldSeconds, stormShrinkSeconds, stormMovePauseSeconds, stormSpeedMps } = settings;
  return { stormGraceSeconds, stormHoldSeconds, stormShrinkSeconds, stormMovePauseSeconds, stormSpeedMps };
}

export function matchingPace(timing: StormTiming): StormPace | null {
  const paces = Object.keys(STORM_PACES) as StormPace[];
  return paces.find(pace => {
    const preset = STORM_PACES[pace].timing;
    return (Object.keys(preset) as (keyof StormTiming)[]).every(key => preset[key] === timing[key]);
  }) ?? null;
}

// Seconds from the start until the first shrink, and until the final zone first moves:
// grace, then every shrink with a hold between each, then one pause. The server stretches a shrink
// when the wall would outrun the speed cap, so the second number is a lower bound.
export function stormTimeline(timing: StormTiming, phases: number) {
  const firstShrink = timing.stormGraceSeconds;
  const moving =
    firstShrink + phases * timing.stormShrinkSeconds + Math.max(0, phases - 1) * timing.stormHoldSeconds + timing.stormMovePauseSeconds;
  return { firstShrink, moving };
}

// "First shrink after 5:00 · final zone starts moving after about 24 min"
export function describeTimeline(timing: StormTiming, phases: number): string {
  const { firstShrink, moving } = stormTimeline(timing, phases);
  const first = firstShrink > 0 ? `First shrink after ${formatClock(firstShrink)}` : 'First shrink right away';
  return `${first} · final zone starts moving after about ${formatMinutes(moving)}`;
}

// m:ss, or h:mm:ss from an hour up
export function formatClock(seconds: number): string {
  const total = Math.max(0, Math.ceil(seconds));
  const h = Math.floor(total / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = String(total % 60).padStart(2, '0');
  return h > 0 ? `${h}:${String(m).padStart(2, '0')}:${s}` : `${m}:${s}`;
}

function formatMinutes(seconds: number): string {
  const minutes = Math.max(1, Math.round(seconds / 60));
  if (minutes < 60) return `${minutes} min`;
  const rest = minutes % 60;
  return rest ? `${Math.floor(minutes / 60)} h ${rest} min` : `${minutes / 60} h`;
}

// Largest final radius the play area allows (the server's limit is 0.9 × the biggest circle that fits),
// rounded down to the stepper's 5 m. For a polygon this measures from the middle of its corners, which is
// exact for the regular shapes the boundary editor makes.
export function finalRadiusLimit(boundary: GameBoundary | null): number {
  if (!boundary) return STORM_FINAL_RADIUS_MAX;
  let fits: number;
  if (boundary.type === 'CIRCLE') {
    fits = boundary.radiusMeters;
  } else {
    const n = boundary.points.length;
    const middle = {
      lat: boundary.points.reduce((sum, p) => sum + p.lat, 0) / n,
      lng: boundary.points.reduce((sum, p) => sum + p.lng, 0) / n,
    };
    fits = -outsideBoundary(middle, boundary).meters;
  }
  return Math.min(STORM_FINAL_RADIUS_MAX, Math.floor((0.9 * fits) / 5) * 5);
}
