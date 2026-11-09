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

const ORIGIN: Local = { x: 0, y: 0 };

// nearest point to `p` (by default the origin) on the segment a–b
function nearestOnSegment(a: Local, b: Local, p: Local = ORIGIN): Local {
  const dx = b.x - a.x;
  const dy = b.y - a.y;
  const lengthSq = dx * dx + dy * dy;
  const t = lengthSq === 0 ? 0 : Math.min(1, Math.max(0, ((p.x - a.x) * dx + (p.y - a.y) * dy) / lengthSq));
  return { x: a.x + t * dx, y: a.y + t * dy };
}

// even-odd ray cast east from `p` (by default the origin), the same test as the server's
function contains(ring: Local[], p: Local = ORIGIN): boolean {
  let inside = false;
  for (let i = 0, j = ring.length - 1; i < ring.length; j = i++) {
    const a = ring[i];
    const b = ring[j];
    if (a.y > p.y !== b.y > p.y && p.x < ((b.x - a.x) * (p.y - a.y)) / (b.y - a.y) + a.x) inside = !inside;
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
  return { meters: contains(ring) ? -distance : distance, bearing: bearingOf(nearest) };
}

// ---- the way back -----------------------------------------------------------------------------
// Safe ground is inside both the play area and the zone. From outside it, the nearest safe point is on
// the play area's edge where that is inside the zone, or on the zone's edge where that is inside the play area.

type Disk = { centre: Local; radius: number };

// a centimetre of slack, so a point computed on a circle's edge still counts as on it
const inDisk = (p: Local, { centre, radius }: Disk) => Math.hypot(p.x - centre.x, p.y - centre.y) <= radius + 0.01;

const along = (a: Local, b: Local, t: number): Local => ({ x: a.x + t * (b.x - a.x), y: a.y + t * (b.y - a.y) });

// where the line through a and b crosses the disk's edge, as fractions of a–b (first ≤ second); null if it misses
function lineCrossings(a: Local, b: Local, { centre, radius }: Disk): [number, number] | null {
  const dx = b.x - a.x;
  const dy = b.y - a.y;
  const fx = a.x - centre.x;
  const fy = a.y - centre.y;
  const lengthSq = dx * dx + dy * dy;
  const half = fx * dx + fy * dy;
  const discriminant = half * half - lengthSq * (fx * fx + fy * fy - radius * radius);
  if (lengthSq === 0 || discriminant <= 0) return null;
  const root = Math.sqrt(discriminant);
  return [(-half - root) / lengthSq, (-half + root) / lengthSq];
}

// angles (around the disk's centre) where its edge crosses the other circle
function circleCrossings(disk: Disk, other: Disk): number[] {
  const dx = other.centre.x - disk.centre.x;
  const dy = other.centre.y - disk.centre.y;
  const d = Math.hypot(dx, dy);
  if (d === 0 || d >= disk.radius + other.radius || d <= Math.abs(disk.radius - other.radius)) return [];
  const cos = (d * d + disk.radius * disk.radius - other.radius * other.radius) / (2 * d * disk.radius);
  const spread = Math.acos(Math.min(1, Math.max(-1, cos)));
  const toOther = Math.atan2(dy, dx);
  return [toOther - spread, toOther + spread];
}

const TURN = 2 * Math.PI;
const wrap = (angle: number) => ((angle % TURN) + TURN) % TURN;

// Cut the disk's edge at `cuts` (angles) and return, for every piece whose middle passes `keep`, its nearest
// point to the origin.
function nearestOnArcs(disk: Disk, cuts: number[], keep: (p: Local) => boolean): Local[] {
  const pointAt = (angle: number): Local => ({
    x: disk.centre.x + disk.radius * Math.cos(angle),
    y: disk.centre.y + disk.radius * Math.sin(angle),
  });
  // the edge comes closest to the origin on the far side of the centre from it
  const closest = Math.atan2(-disk.centre.y, -disk.centre.x);
  if (cuts.length === 0) return keep(pointAt(closest)) ? [pointAt(closest)] : [];
  const sorted = cuts.map(wrap).sort((a, b) => a - b);
  const found: Local[] = [];
  for (let i = 0; i < sorted.length; i++) {
    const start = sorted[i];
    const end = i + 1 < sorted.length ? sorted[i + 1] : sorted[0] + TURN;
    if (end - start < 1e-9 || !keep(pointAt((start + end) / 2))) continue;
    // past the closest angle, distance only grows towards either end of the piece
    const into = wrap(closest - start);
    if (into <= end - start) found.push(pointAt(start + into));
    else found.push(pointAt(start), pointAt(end));
  }
  return found;
}

// How far `at` is from the nearest safe point, and the bearing to it. Null if the play area and the zone
// don't overlap.
function outsideSafeArea(at: GeoPoint, zone: StormCircle, boundary: GameBoundary): Outside | null {
  const disk: Disk = { centre: toLocal(at, zone.center), radius: zone.radiusMeters };
  const found: Local[] = [];
  if (boundary.type === 'CIRCLE') {
    const area: Disk = { centre: toLocal(at, boundary.center), radius: boundary.radiusMeters };
    found.push(...nearestOnArcs(area, circleCrossings(area, disk), p => inDisk(p, disk)));
    found.push(...nearestOnArcs(disk, circleCrossings(disk, area), p => inDisk(p, area)));
  } else {
    const ring = boundary.points.map(p => toLocal(at, p));
    const cuts: number[] = [];
    for (let i = 0; i < ring.length; i++) {
      const a = ring[i];
      const b = ring[(i + 1) % ring.length];
      const crossings = lineCrossings(a, b, disk);
      if (!crossings) continue;
      // the part of this edge inside the zone
      const from = Math.max(0, crossings[0]);
      const to = Math.min(1, crossings[1]);
      if (from <= to) found.push(nearestOnSegment(along(a, b, from), along(a, b, to)));
      for (const t of crossings) {
        if (t < 0 || t > 1) continue;
        const p = along(a, b, t);
        cuts.push(Math.atan2(p.y - disk.centre.y, p.x - disk.centre.x));
      }
    }
    found.push(...nearestOnArcs(disk, cuts, p => contains(ring, p)));
  }
  if (found.length === 0) return null;
  const nearest = found.reduce((best, p) => (Math.hypot(p.x, p.y) < Math.hypot(best.x, best.y) ? p : best));
  return { meters: Math.hypot(nearest.x, nearest.y), bearing: bearingOf(nearest) };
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
// (at most 50 m). Null when safe. The way back points at the nearest ground inside both; if they somehow
// don't overlap, at whichever is further away.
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
  const way =
    (boundary && outsideSafeArea(at, zone, boundary)) ??
    (fromArea && fromArea.meters > fromZone.meters ? fromArea : fromZone);
  return { outsidePlayArea, metersToSafety: way.meters, bearing: way.bearing, heading: compassPoint(way.bearing) };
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

// ---- the biggest circle that fits -------------------------------------------------------------
// A copy of the server's search (BoundaryGeometry): same projection around the corners' average, same grid,
// same refinement, so the two land within a few centimetres of each other.

const GRID_CELLS = 48; // grid search resolution
const REFINE_CANDIDATES = 8; // best grid cells refined by local search
const REFINE_STOP = 0.01; // metres
// taken off the result, so rounding differences between here and the server can't put the limit above theirs
const INSCRIBED_MARGIN_M = 1;

// distance from p to the ring's edge: positive inside, negative outside
function clearance(ring: Local[], p: Local): number {
  let best = Infinity;
  for (let i = 0, j = ring.length - 1; i < ring.length; j = i++) {
    const q = nearestOnSegment(ring[i], ring[j], p);
    best = Math.min(best, Math.hypot(p.x - q.x, p.y - q.y));
  }
  return contains(ring, p) ? best : -best;
}

// shrinking compass search for a spot further from the edge
function refine(ring: Local[], start: Local, clear: number, step: number): number {
  let { x, y } = start;
  let c = clear;
  for (let iter = 0; iter < 10_000 && step > REFINE_STOP; iter++) {
    let best = { x, y, c };
    for (let d = 0; d < 8; d++) {
      const angle = (d * Math.PI) / 4;
      const p = { x: x + step * Math.cos(angle), y: y + step * Math.sin(angle) };
      const pc = clearance(ring, p);
      if (pc > best.c) best = { ...p, c: pc };
    }
    if (best.c > c) ({ x, y, c } = best);
    else step /= 2;
  }
  return c;
}

// Radius of the biggest circle inside a polygon: grid search over its bounding box, then refine the best cells.
function inscribedRadius(points: GeoPoint[]): number {
  if (points.length < 3) return 0;
  const first = points[0];
  const last = points[points.length - 1];
  const corners = points.length > 3 && first.lat === last.lat && first.lng === last.lng ? points.slice(0, -1) : points;
  const lat0 = corners.reduce((sum, p) => sum + p.lat, 0) / corners.length;
  const lng0 = corners.reduce((sum, p) => sum + p.lng, 0) / corners.length;
  const cosLat0 = Math.cos(lat0 * (Math.PI / 180));
  const ring = corners.map(p => ({
    x: (p.lng - lng0) * cosLat0 * METERS_PER_DEGREE_LAT,
    y: (p.lat - lat0) * METERS_PER_DEGREE_LAT,
  }));
  const minX = Math.min(...ring.map(p => p.x));
  const maxX = Math.max(...ring.map(p => p.x));
  const minY = Math.min(...ring.map(p => p.y));
  const maxY = Math.max(...ring.map(p => p.y));
  const cell = Math.max(maxX - minX, maxY - minY) / GRID_CELLS;
  if (!(cell > 0)) return 0;
  const candidates: { p: Local; c: number }[] = [];
  for (let i = 0; i < Math.ceil((maxX - minX) / cell); i++) {
    for (let j = 0; j < Math.ceil((maxY - minY) / cell); j++) {
      const p = { x: minX + (i + 0.5) * cell, y: minY + (j + 0.5) * cell };
      const c = clearance(ring, p);
      if (c > 0) candidates.push({ p, c });
    }
  }
  // a sliver no grid cell lands in: measure from the corners' average
  if (candidates.length === 0) return Math.max(0, clearance(ring, ORIGIN));
  candidates.sort((a, b) => b.c - a.c);
  let best = candidates[0].c;
  for (const { p, c } of candidates.slice(0, REFINE_CANDIDATES)) best = Math.max(best, refine(ring, p, c, cell / 2));
  return best;
}

// the search takes a few milliseconds and the lobby asks on every render, so remember the last answer
let lastInscribed: { points: GeoPoint[]; radius: number } | null = null;

function cachedInscribedRadius(points: GeoPoint[]): number {
  const last = lastInscribed;
  if (last?.points.length === points.length && last.points.every((p, i) => p.lat === points[i].lat && p.lng === points[i].lng)) {
    return last.radius;
  }
  const radius = inscribedRadius(points);
  lastInscribed = { points: points.map(p => ({ ...p })), radius };
  return radius;
}

// Largest final radius the play area allows (the server's limit is 0.9 × the biggest circle that fits),
// rounded down to the stepper's 5 m.
export function finalRadiusLimit(boundary: GameBoundary | null): number {
  if (!boundary) return STORM_FINAL_RADIUS_MAX;
  const limit =
    boundary.type === 'CIRCLE' ? 0.9 * boundary.radiusMeters : 0.9 * cachedInscribedRadius(boundary.points) - INSCRIBED_MARGIN_M;
  return Math.min(STORM_FINAL_RADIUS_MAX, Math.floor(limit / 5) * 5);
}
