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
// Moving, turning and sizing a shape while the host drags it. Whether the result is a valid play area,
// and turning a freehand stroke into one, is the server's job (api.checkPlayArea, api.playAreaFromStroke).

// presets are sized to stay inside the server's limits: a circle of 50 m to 5 km, a span of at most
// 10 km (a square's corners are 2 × 4.5 km apart)
const PRESET_RADIUS_MIN = 50;
const PRESET_RADIUS_MAX = 4500;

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

/** A preset shape centred on `center`, `radiusMeters` from the middle to the corners, as an editable polygon or circle. */
export function presetAt(shape: PresetShape, center: GeoPoint, radiusMeters: number): GameBoundary {
    const radius = Math.min(PRESET_RADIUS_MAX, Math.max(PRESET_RADIUS_MIN, Math.round(radiusMeters / 10) * 10));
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
