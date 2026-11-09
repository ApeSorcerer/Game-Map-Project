import type { GameBoundary, GeoPoint } from '../types';
import L from 'leaflet';

export const METERS_PER_DEGREE_LAT = 111320;
export type PresetShape = 'SQUARE' | 'TRIANGLE' | 'CIRCLE';

// Builds the boundary in JSON fromat for a preset shape based on center.
export function presetBoundary(shape: PresetShape, center: GeoPoint, radiusMeters: number): GameBoundary {
    switch (shape) {
        case 'CIRCLE':
            return { type: 'CIRCLE', center, radiusMeters };
        case 'SQUARE':   // 45 degress points NE from centre.
            return { type: 'POLYGON', points: regularPolygon(center, radiusMeters, 4, 45)};
        case 'TRIANGLE': // 0 degrees points north
            return { type: 'POLYGON', points: regularPolygon(center, radiusMeters, 3, 0)};

    }
}

// builds the corners of a regular polygon, clockwise.
function regularPolygon(center: GeoPoint, radiusMeters: number, sides: number, startDegrees: number): GeoPoint[] {
    const corners: GeoPoint[] = [];
    for (let i = 0; i < sides; i++) {
        // square = 90, triangle = 120 
        const degrees = startDegrees + (360 / sides) * i;
        const radians = (degrees * Math.PI) / 180;
        const north = radiusMeters * Math.cos(radians);
        const east = radiusMeters * Math.sin(radians);
        corners.push(offsetPoint(center, north, east));
    }
    //returns list of corners with lats and lngs
    return corners;
}

//  Returns lat and lng of point you reach when you walk x metres east and y metres north,
//  from a point (from).
// Used to calculate points of a square from centre (will use hosts location).
export function offsetPoint(from: GeoPoint, northMeters: number, eastMeters: number): GeoPoint {
    // MPDLng changes based on how far you are from the equator. 
    const metersPerDegreeLng = METERS_PER_DEGREE_LAT * Math.cos((from.lat * Math.PI) / 180);
    return {
        lat: from.lat + northMeters / METERS_PER_DEGREE_LAT,
        lng: from.lng + eastMeters / metersPerDegreeLng,
    };
}

const BOUNDARY_STYLE: L.PathOptions = { color: '#a3238e', weight: 3, fillOpacity: 0.08 };

// Clears layer and draws boundary on it, returns drawn shape or null.
// `style` overrides the default look, e.g. an unfilled outline on the game map.
export function drawBoundary(layer: L.LayerGroup, boundary: GameBoundary | null, style: L.PathOptions = {}) {
    // the boundary gets its own layer, this clears last boundary
    layer.clearLayers();
    // returns if no boundary
    if (!boundary) return null;

    const shape = 
        boundary.type === 'CIRCLE'
        // Circle takes radius
        ? L.circle([boundary.center.lat, boundary.center.lng], { ...BOUNDARY_STYLE, ...style, radius: boundary.radiusMeters })
        // otherwise map points as pairs
        : L.polygon(boundary.points.map(p => [p.lat, p.lng] as L.LatLngTuple), { ...BOUNDARY_STYLE, ...style });

    shape.addTo(layer);
    return shape;
}


// ---- editing ----------------------------------------------------------------------------------
// Limits the server enforces (BoundaryValidator.java); the editor checks them first so Done never
// hands the lobby a play area that won't save.
export const CIRCLE_RADIUS_MIN = 50;
export const CIRCLE_RADIUS_MAX = 5000;
export const POLYGON_POINTS_MAX = 30;
const PRESET_RADIUS_MAX = 4500;
const SPAN_MIN = 20;
const SPAN_MAX = 10000;
// a freehand outline is simplified to at most this many corners: enough for its shape, few enough to grab
const DRAWN_POINTS_TARGET = 16;

type Local = { x: number; y: number };

// metres east (x) and north (y) of `origin`
function toLocal(origin: GeoPoint, p: GeoPoint): Local {
    const metersPerDegreeLng = METERS_PER_DEGREE_LAT * Math.cos((origin.lat * Math.PI) / 180);
    return { x: (p.lng - origin.lng) * metersPerDegreeLng, y: (p.lat - origin.lat) * METERS_PER_DEGREE_LAT };
}

/** Metres north and east from `from` to `to`. */
export function offsetBetween(from: GeoPoint, to: GeoPoint): { north: number; east: number } {
    const { x, y } = toLocal(from, to);
    return { north: y, east: x };
}

export function metersBetween(a: GeoPoint, b: GeoPoint): number {
    const { x, y } = toLocal(a, b);
    return Math.hypot(x, y);
}

// largest distance between any two corners
function spanOf(points: GeoPoint[]): number {
    let span = 0;
    for (let i = 0; i < points.length; i++) {
        for (let j = i + 1; j < points.length; j++) span = Math.max(span, metersBetween(points[i], points[j]));
    }
    return span;
}

export function boundarySpan(boundary: GameBoundary): number {
    return boundary.type === 'CIRCLE' ? 2 * boundary.radiusMeters : spanOf(boundary.points);
}

// which side of the line a -> b point p is on: positive left, negative right
function side(a: Local, b: Local, p: Local): number {
    return (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x);
}

// whether two edges cross, as the server checks it: each one's ends are strictly either side of the other
function segmentsCross(a1: Local, a2: Local, b1: Local, b2: Local): boolean {
    const d1 = side(b1, b2, a1), d2 = side(b1, b2, a2), d3 = side(a1, a2, b1), d4 = side(a1, a2, b2);
    return ((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) && ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0));
}

function hasCrossingEdges(points: GeoPoint[]): boolean {
    return ringCrosses(points.map(p => toLocal(points[0], p)));
}

function ringCrosses(ring: Local[]): boolean {
    const n = ring.length;
    for (let i = 0; i < n; i++) {
        for (let j = i + 1; j < n; j++) {
            if (j === i + 1 || (i === 0 && j === n - 1)) continue; // neighbours share a corner
            if (segmentsCross(ring[i], ring[(i + 1) % n], ring[j], ring[(j + 1) % n])) return true;
        }
    }
    return false;
}

// area in square metres
function areaOf(points: GeoPoint[]): number {
    return localArea(points.map(p => toLocal(points[0], p)));
}

/** What's wrong with a play area, in words for the host, or null when it's fine to save. */
export function boundaryProblem(boundary: GameBoundary): string | null {
    const corners = boundary.type === 'CIRCLE' ? [boundary.center] : boundary.points;
    if (!corners.every(p => Math.abs(p.lat) <= 90 && Math.abs(p.lng) <= 180)) return 'Part of the play area is off the edge of the map.';
    if (boundary.type === 'CIRCLE') {
        if (boundary.radiusMeters < CIRCLE_RADIUS_MIN) return `Make the circle at least ${CIRCLE_RADIUS_MIN} m from the middle to the edge.`;
        if (boundary.radiusMeters > CIRCLE_RADIUS_MAX) return `Make the circle at most ${CIRCLE_RADIUS_MAX} m from the middle to the edge.`;
        return null;
    }
    const { points } = boundary;
    if (points.length < 3) return 'A play area needs at least 3 corners.';
    if (points.length > POLYGON_POINTS_MAX) return `Use at most ${POLYGON_POINTS_MAX} corners. Remove ${points.length - POLYGON_POINTS_MAX}.`;
    const span = spanOf(points);
    if (span > SPAN_MAX) return `Make the play area at most ${SPAN_MAX / 1000} km across.`;
    // before the area: the halves of a crossed outline cancel out in it
    if (hasCrossingEdges(points)) return 'The edges cross. Drag a corner so the outline doesn\'t cross itself.';
    // a sliver has a span but no room to play in; the server only checks the span
    if (span < SPAN_MIN) return `Make the play area at least ${SPAN_MIN} m across.`;
    if (areaOf(points) < SPAN_MIN * SPAN_MIN) return 'The play area is too thin. Make it wider.';
    return null;
}

/** The middle of a play area: a circle's centre, or the centre of a polygon's area. */
export function boundaryCenter(boundary: GameBoundary): GeoPoint {
    if (boundary.type === 'CIRCLE') return boundary.center;
    const { points } = boundary;
    const origin = points[0];
    const ring = points.map(p => toLocal(origin, p));
    let twice = 0, cx = 0, cy = 0;
    for (let i = 0; i < ring.length; i++) {
        const a = ring[i];
        const b = ring[(i + 1) % ring.length];
        const cross = a.x * b.y - b.x * a.y;
        twice += cross;
        cx += (a.x + b.x) * cross;
        cy += (a.y + b.y) * cross;
    }
    cx /= 3 * twice;
    cy /= 3 * twice;
    // A flat outline has no area to take the centre of, and a crossed one whose halves nearly cancel
    // can have it far away; use the corners' average then, so the handles stay on the shape.
    const xs = ring.map(p => p.x);
    const ys = ring.map(p => p.y);
    const inBox = cx >= Math.min(...xs) && cx <= Math.max(...xs) && cy >= Math.min(...ys) && cy <= Math.max(...ys);
    if (Math.abs(twice) < 1e-6 || !inBox) {
        cx = xs.reduce((sum, x) => sum + x, 0) / ring.length;
        cy = ys.reduce((sum, y) => sum + y, 0) / ring.length;
    }
    return offsetPoint(origin, cy, cx);
}

/** The play area moved so its middle (boundaryCenter) lands on `to`, keeping its size in metres. */
export function moveBoundary(boundary: GameBoundary, to: GeoPoint): GameBoundary {
    if (boundary.type === 'CIRCLE') return { ...boundary, center: to };
    const from = boundaryCenter(boundary);
    return { type: 'POLYGON', points: boundary.points.map(p => {
        const { x, y } = toLocal(from, p);
        return offsetPoint(to, y, x);
    }) };
}

/** The play area turned by `radians` (clockwise, as on a compass) and scaled by `scale` about its middle. */
export function transformBoundary(boundary: GameBoundary, scale: number, radians: number): GameBoundary {
    if (boundary.type === 'CIRCLE') return { ...boundary, radiusMeters: boundary.radiusMeters * scale };
    const middle = boundaryCenter(boundary);
    const cos = Math.cos(radians);
    const sin = Math.sin(radians);
    return { type: 'POLYGON', points: boundary.points.map(p => {
        const { x, y } = toLocal(middle, p);
        return offsetPoint(middle, scale * (y * cos - x * sin), scale * (x * cos + y * sin));
    }) };
}

/** How far the corner furthest from the middle is, in metres (a circle's radius). */
export function boundaryReach(boundary: GameBoundary): number {
    if (boundary.type === 'CIRCLE') return boundary.radiusMeters;
    const middle = boundaryCenter(boundary);
    return Math.max(...boundary.points.map(p => metersBetween(middle, p)));
}

/**
 * The play area moved by whole turns of the globe so its middle is between -180° and 180° longitude.
 * Leaflet repeats the world sideways, and a shape drawn on a copy has longitudes like 351°; moving the
 * whole shape keeps it in one piece where wrapping each point wouldn't.
 */
export function wrapBoundary(boundary: GameBoundary): GameBoundary {
    if (boundary.type === 'POLYGON' && boundary.points.length === 0) return boundary;
    // the corners' average, not the area's centre, which a nearly cancelling crossed outline can put far away
    const lngs = boundary.type === 'CIRCLE' ? [boundary.center.lng] : boundary.points.map(p => p.lng);
    const turns = Math.round(lngs.reduce((sum, lng) => sum + lng, 0) / lngs.length / 360);
    if (turns === 0) return boundary;
    const shift = (p: GeoPoint) => ({ lat: p.lat, lng: p.lng - 360 * turns });
    return boundary.type === 'CIRCLE'
        ? { ...boundary, center: shift(boundary.center) }
        : { type: 'POLYGON', points: boundary.points.map(shift) };
}

// squared distance from p to the segment a–b
function distanceToSegmentSq(p: Local, a: Local, b: Local): number {
    const dx = b.x - a.x;
    const dy = b.y - a.y;
    const lengthSq = dx * dx + dy * dy;
    const t = lengthSq === 0 ? 0 : Math.min(1, Math.max(0, ((p.x - a.x) * dx + (p.y - a.y) * dy) / lengthSq));
    const ex = a.x + t * dx - p.x;
    const ey = a.y + t * dy - p.y;
    return ex * ex + ey * ey;
}

// Ramer–Douglas–Peucker: the indices of the points to keep so nothing strays more than `tolerance`
function simplify(points: Local[], tolerance: number): Local[] {
    if (points.length < 3) return points;
    const keep = new Array<boolean>(points.length).fill(false);
    keep[0] = keep[points.length - 1] = true;
    const stack: [number, number][] = [[0, points.length - 1]];
    const toleranceSq = tolerance * tolerance;
    while (stack.length) {
        const [first, last] = stack.pop()!;
        let worst = -1, worstSq = toleranceSq;
        for (let i = first + 1; i < last; i++) {
            const d = distanceToSegmentSq(points[i], points[first], points[last]);
            if (d > worstSq) {
                worst = i;
                worstSq = d;
            }
        }
        if (worst !== -1) {
            keep[worst] = true;
            stack.push([first, worst], [worst, last]);
        }
    }
    return points.filter((_, i) => keep[i]);
}

// where segment a1–a2 crosses b1–b2 (strictly, as segmentsCross), or null
function crossingPoint(a1: Local, a2: Local, b1: Local, b2: Local): Local | null {
    if (!segmentsCross(a1, a2, b1, b2)) return null;
    const d1 = side(b1, b2, a1);
    const d2 = side(b1, b2, a2);
    const t = d1 / (d1 - d2);
    return { x: a1.x + (a2.x - a1.x) * t, y: a1.y + (a2.y - a1.y) * t };
}

// A loop drawn by hand usually runs a little past where it started. Cut it where the end crosses the
// beginning, so the overshoot doesn't become a hook that crosses the outline.
// The most of a stroke that can be overshoot: a loop carried on for 80° past its start is about 18%,
// more with a wobble.
const OVERSHOOT_SHARE = 0.25;

function closeLoop(stroke: Local[]): Local[] {
    const n = stroke.length;
    if (n < 6) return stroke;
    const distance = (a: Local, b: Local) => Math.hypot(a.x - b.x, a.y - b.y);
    const along = [0];
    for (let k = 1; k < n; k++) along.push(along[k - 1] + distance(stroke[k], stroke[k - 1]));
    const total = along[n - 1];
    // Overshoot is judged by its shape, not its heading: a short run-on that heads off and doesn't come
    // back. An inlet, a gap or the far side of a strip comes back out again, and a second lobe past a
    // narrow neck is long, so neither is cut off even when it passes close to the start.
    const runsOn = (points: Local[], from: Local) => {
        let furthest = 0;
        for (const p of points) furthest = Math.max(furthest, distance(p, from));
        return points.length === 0 || distance(points[points.length - 1], from) >= 0.7 * furthest;
    };
    const short = (length: number) => length <= OVERSHOOT_SHARE * total;

    // the start and the end of the stroke; a crossing in between is the host's own figure, left alone
    const headEnd = Math.floor(n * 0.4);
    const tailStart = Math.ceil(n * 0.6);
    for (let j = tailStart; j < n - 1; j++) {
        for (let i = 0; i < headEnd && i < j - 1; i++) {
            const at = crossingPoint(stroke[j], stroke[j + 1], stroke[i], stroke[i + 1]);
            if (!at) continue;
            // what's cut: the end after the crossing, and the start before it, each read from the crossing
            const end = stroke.slice(j + 1);
            const start = stroke.slice(0, i + 1).reverse();
            if (short(total - along[j + 1]) && short(along[i]) && runsOn(end, at) && runsOn(start, at)) {
                return [at, ...stroke.slice(i + 1, j + 1)];
            }
        }
    }

    // The end can also run on past the start without crossing it. Then stop it where it came closest
    // to the start, if that's close and what follows is overshoot. A stroke that simply ends short of
    // its start is left alone.
    let span = 0;
    for (const p of stroke) span = Math.max(span, distance(p, stroke[0]));
    let closest = -1;
    let closestDistance = span * 0.15;
    for (let j = tailStart; j < n; j++) {
        const d = distance(stroke[j], stroke[0]);
        if (d < closestDistance) {
            closest = j;
            closestDistance = d;
        }
    }
    if (closest === -1) return stroke;
    const after = stroke.slice(closest);
    const endDistance = distance(stroke[n - 1], stroke[0]);
    const overshoot = endDistance >= 2 * closestDistance && short(total - along[closest]) && runsOn(after, stroke[0]);
    return overshoot ? stroke.slice(0, closest + 1) : stroke;
}

/**
 * Turns a freehand outline into a polygon with few enough corners to edit and save, or null when the
 * stroke was too small to be a play area (a tap, a short flick).
 */
export function polygonFromStroke(stroke: GeoPoint[]): GameBoundary | null {
    if (stroke.length < 3) return null;
    const origin = stroke[0];
    const local = closeLoop(stroke.map(p => toLocal(origin, p)));
    const span = spanOf(stroke);
    if (span < SPAN_MIN) return null;
    // A closed loop: start and end are the same corner, so the stroke is split at its farthest point
    // and each half simplified, which keeps that far corner where the host drew it.
    let far = 0;
    for (let i = 1; i < local.length; i++) if (Math.hypot(local[i].x, local[i].y) > Math.hypot(local[far].x, local[far].y)) far = i;
    const outline = (tolerance: number) => {
        const first = simplify(local.slice(0, far + 1), tolerance);
        const second = simplify([...local.slice(far), local[0]], tolerance);
        return straighten(tidy([...first, ...second.slice(1, -1)]), tolerance);
    };
    // Every outline from barely simplified to very simplified. Each is judged by how far it strays from
    // the drawn line (the simplifying tolerance, at most 3% of the size) and how much area it gains or
    // loses (at most 5%). Take the simplest that's faithful on both with few enough corners to grab; if
    // none is (waves, a narrow strip, the arm of an L), more corners up to the limit; only then loosen.
    const drawnArea = localArea(local);
    const candidates: { ring: Local[]; tolerance: number; error: number }[] = [];
    for (let tolerance = 0.5; tolerance < span; tolerance *= 1.3) {
        const ring = outline(tolerance);
        if (ring.length < 3) break;
        if (ring.length <= POLYGON_POINTS_MAX) {
            candidates.push({ ring, tolerance, error: Math.abs(localArea(ring) - drawnArea) / drawnArea });
        }
    }
    // Simplifying a hairpin or a comb can make its sides cross where the drawing didn't. Prefer outlines
    // that don't, if they're still close to the drawing; a crude one could drop a whole arm without a
    // word, where a close one that crosses is shown in red for the host to fix.
    const uncrossed = candidates.filter(c => !ringCrosses(c.ring) && c.error <= 0.1);
    if (uncrossed.length) candidates.splice(0, candidates.length, ...uncrossed);
    const close = (c: typeof candidates[number]) => c.tolerance <= span * 0.03 && c.error <= 0.05;
    const graspable = (c: typeof candidates[number]) => c.ring.length <= DRAWN_POINTS_TARGET;
    const best = (candidates.filter(c => close(c) && graspable(c)).at(-1)
        ?? candidates.filter(close).at(-1)
        ?? candidates.filter(c => c.error <= 0.1 && graspable(c)).at(-1)
        ?? candidates.filter(c => c.error <= 0.1).at(-1)
        // too intricate to keep that close within the limit: the closest that fits
        ?? candidates.reduce<typeof candidates[number] | undefined>((a, c) => (!a || c.error < a.error ? c : a), undefined))?.ring;
    if (!best || best.length < 3) return null;
    return { type: 'POLYGON', points: best.map(p => offsetPoint(origin, p.y, p.x)) };
}

// Drops corners within a couple of metres of the last one kept, e.g. where the end of the stroke met its
// start. Only that close: in a narrow strip, corners a few metres apart are the strip's ends.
const SAME_CORNER_M = 2;
function tidy(ring: Local[]): Local[] {
    const spaced: Local[] = [];
    for (const p of ring) {
        const last = spaced.at(-1);
        if (!last || Math.hypot(p.x - last.x, p.y - last.y) >= SAME_CORNER_M) spaced.push(p);
    }
    while (spaced.length > 3 && Math.hypot(spaced[0].x - spaced.at(-1)!.x, spaced[0].y - spaced.at(-1)!.y) < SAME_CORNER_M) spaced.pop();
    return spaced;
}

// Drops corners that sit within `tolerance` of the straight line between their neighbours. The stroke's
// start and the point split at are always kept by the simplifying, even halfway along a straight edge.
function straighten(ring: Local[], tolerance: number): Local[] {
    const kept = [...ring];
    for (let i = 0; i < kept.length && kept.length > 3; ) {
        const before = kept[(i - 1 + kept.length) % kept.length];
        const after = kept[(i + 1) % kept.length];
        if (distanceToSegmentSq(kept[i], before, after) < tolerance * tolerance) kept.splice(i, 1);
        else i++;
    }
    return kept;
}

// shoelace area of a ring in the local frame, in square metres
function localArea(ring: Local[]): number {
    let twice = 0;
    for (let i = 0; i < ring.length; i++) {
        const a = ring[i];
        const b = ring[(i + 1) % ring.length];
        twice += a.x * b.y - b.x * a.y;
    }
    return Math.abs(twice) / 2;
}

/** A preset shape centred on `center`, `radiusMeters` from the middle to the corners, as an editable polygon or circle. */
export function presetAt(shape: PresetShape, center: GeoPoint, radiusMeters: number): GameBoundary {
    // 4.5 km, not the circle's 5 km: a square's corners are 2 × this apart, and must stay under 10 km
    const radius = Math.min(PRESET_RADIUS_MAX, Math.max(CIRCLE_RADIUS_MIN, Math.round(radiusMeters / 10) * 10));
    return presetBoundary(shape, center, radius);
}

/** "Circle, 300 m radius" or "7 corners, 640 m across", for the lobby and the editor. */
export function describeBoundary(boundary: GameBoundary): string {
    if (boundary.type === 'CIRCLE') return `Circle, ${formatDistance(boundary.radiusMeters)} radius`;
    return `${boundary.points.length} corners, ${formatDistance(spanOf(boundary.points))} across`;
}

function formatDistance(meters: number): string {
    return meters >= 1000 ? `${(meters / 1000).toFixed(1).replace(/\.0$/, '')} km` : `${Math.round(meters)} m`;
}
