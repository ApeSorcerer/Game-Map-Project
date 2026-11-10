import type L from 'leaflet';

import { METERS_PER_DEGREE_LAT, offsetPoint } from './boundary';
import type { GameBoundary, GeoPoint, StormCircle, StormPacePreview, StormSegment } from '../types';

// The server plans the storm and judges who is in it. This file only animates
// the zone between its messages, draws it, and words its numbers.

// ---- the zone over time -----------------------------------------------------------------------

// a longitude difference the short way round, in [-180, 180): across the 180° meridian it is small
function lngDelta(from: number, to: number): number {
  const d = to - from;
  return d - 360 * Math.floor((d + 180) / 360);
}

// close enough for a metre test: play areas are at most about 10 km across
function distanceMeters(a: GeoPoint, b: GeoPoint): number {
  const metersPerDegreeLng = METERS_PER_DEGREE_LAT * Math.cos((a.lat * Math.PI) / 180);
  return Math.hypot(lngDelta(a.lng, b.lng) * metersPerDegreeLng, (b.lat - a.lat) * METERS_PER_DEGREE_LAT);
}

// Where the zone is at `nowServerMs`: from `from` to `to` linearly over the segment, held at either end.
// The longitude goes the short way round, like the server's, so a zone crossing 180° doesn't sweep the globe.
export function zoneAt(segment: StormSegment, nowServerMs: number): StormCircle {
  const { from, to, startsAt, endsAt } = segment;
  const t = endsAt > startsAt ? Math.min(1, Math.max(0, (nowServerMs - startsAt) / (endsAt - startsAt))) : 1;
  const mix = (a: number, b: number) => a + (b - a) * t;
  return {
    center: { lat: mix(from.center.lat, to.center.lat), lng: from.center.lng + lngDelta(from.center.lng, to.center.lng) * t },
    radiusMeters: mix(from.radiusMeters, to.radiusMeters),
  };
}

/**
 * The zone moved onto the play area's copy of the world, so the two are drawn side by side near the 180°
 * meridian (the server keeps longitudes within ±180°; a zone centred just past it would otherwise be drawn on
 * the far side of the map).
 */
export function zoneNearPlayArea(zone: StormCircle, boundary: GameBoundary | null): StormCircle {
  if (!boundary) return zone;
  const anchor = playAreaLng(boundary);
  return { ...zone, center: { lat: zone.center.lat, lng: anchor + lngDelta(anchor, zone.center.lng) } };
}

const playAreaLng = (boundary: GameBoundary) => (boundary.type === 'CIRCLE' ? boundary.center.lng : boundary.points[0].lng);

export const isAnimating = (segment: StormSegment) => segment.kind === 'SHRINK' || segment.kind === 'MOVE';

// within a metre: close enough that a dashed outline on top would only be noise
export function sameCircle(a: StormCircle, b: StormCircle): boolean {
  return Math.abs(a.radiusMeters - b.radiusMeters) < 1 && distanceMeters(a.center, b.center) < 1;
}

// ---- drawing ----------------------------------------------------------------------------------

const ZONE_EDGE_POINTS = 96;

// One world's width centred on `lng`, so it encloses a safe area drawn near there even past ±180°.
// Leaflet clamps latitude to what Web Mercator can show, so this covers the whole map.
function worldAround(lng: number): L.LatLngTuple[] {
  return [
    [-90, lng - 180],
    [-90, lng + 180],
    [90, lng + 180],
    [90, lng - 180],
  ];
}

function circleLatLngs({ center, radiusMeters }: StormCircle): L.LatLngTuple[] {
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
  const circle = circleLatLngs(zoneNearPlayArea(zone, boundary));
  const world = worldAround(boundary ? playAreaLng(boundary) : zone.center.lng);
  if (!boundary) return [world, circle];
  const safe = clipToConvex(boundaryLatLngs(boundary), circle);
  return safe.length >= 3 ? [world, safe] : [world];
}

// ---- words -----------------------------------------------------------------------------------

const COMPASS = ['N', 'NE', 'E', 'SE', 'S', 'SW', 'W', 'NW'] as const;

// "NE" for a compass bearing in degrees
export function compassPoint(bearing: number): (typeof COMPASS)[number] {
  return COMPASS[Math.round(bearing / 45) % 8];
}

// m:ss, or h:mm:ss from an hour up
export function formatClock(seconds: number): string {
  const total = Math.max(0, Math.ceil(seconds));
  const h = Math.floor(total / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = String(total % 60).padStart(2, '0');
  return h > 0 ? `${h}:${String(m).padStart(2, '0')}:${s}` : `${m}:${s}`;
}

// "45 s" (to 5 s) under a minute and a half, minutes up to two hours, then "2 h 5 min"
export function formatDuration(seconds: number): string {
  if (seconds < 90) return `${Math.max(5, Math.round(seconds / 5) * 5)} s`;
  const minutes = Math.round(seconds / 60);
  if (minutes < 120) return `${minutes} min`;
  const rest = minutes % 60;
  return rest ? `${Math.floor(minutes / 60)} h ${rest} min` : `${minutes / 60} h`;
}

// How long until the zone reaches its final size: "about 25 min", or a range like "20–31 min"
export function describeFinalSizeTime({ finalSizeFastestSeconds, finalSizeSlowestSeconds }: StormPacePreview): string {
  const low = formatDuration(finalSizeFastestSeconds);
  const high = formatDuration(finalSizeSlowestSeconds);
  if (low === high) return `about ${low}`;
  // "20–31 min" rather than "20 min–31 min", when both are a number and the same unit
  const [lowNumber, lowUnit, ...lowRest] = low.split(' ');
  const [, highUnit, ...highRest] = high.split(' ');
  return lowUnit === highUnit && lowRest.length === 0 && highRest.length === 0 ? `${lowNumber}–${high}` : `${low}–${high}`;
}
