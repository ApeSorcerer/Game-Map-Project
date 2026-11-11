// Builds frontend boundaries & validates boundaries as 
// they are being edited.
import type { GameBoundary, GeoPoint } from '../types';
import L from 'leaflet';

const METERS_PER_DEGREE_LAT = 111320;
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

const BOUNDARY_STYLE: L.PathOptions = { color: '#FF474D', weight: 3, fill: false, interactive: false };
const DRAFT_STYLE: L.PathOptions = { ...BOUNDARY_STYLE, dashArray: '6 6'};
const CORNER_STYLE: L.CircleMarkerOptions = { radius: 5, color: '#FF474D', weight: 2, fillColor: '#ffffff', fillOpacity: 1, interactive: false,}; 
// Outside of boundary is opaque red.
const MASK_STYLE: L.PathOptions = { stroke: false, fillColor: '#FF474D', fillOpacity: 0.30, interactive: false };
// Corners of leaflet map:
const WORLD: L.LatLngTuple[] = [[-85, -180], [-85, 180], [85, 180], [85, -180]];

function circlePoints(center: GeoPoint, radiusMeters: number, steps = 100): GeoPoint[] {
    const points: GeoPoint[] = [];
    for (let i = 0; i < steps; i++) {
        const radians = (2 *Math.PI * i) / steps;
        points.push(offsetPoint(center, radiusMeters * Math.cos(radians), radiusMeters * Math.sin(radians)));
    }
    return points;
}

function drawOutsideBorder(layer: L.LayerGroup, hole: L.LatLngTuple[]) {
    L.polygon([WORLD, hole], MASK_STYLE).addTo(layer);
}
// Clears layer and draws boundary on it, returns drawn shape or null.
export function drawBoundary(layer: L.LayerGroup, boundary: GameBoundary | null, showCorners = false) {
    // the boundary gets its own layer, this clears last boundary
    layer.clearLayers();
    // returns if no boundary
    if (!boundary) return null;

    // draws circle layer
    if (boundary.type === 'CIRCLE') {
        const ring = circlePoints(boundary.center, boundary.radiusMeters).map(p => [p.lat, p.lng] as L.LatLngTuple);
        drawOutsideBorder(layer, ring);
        const outline = L.polygon(ring, BOUNDARY_STYLE);
        outline.addTo(layer);
        return outline;
    }

    // leafleat Points
    const latLngs = boundary.points.map(p => [p.lat, p.lng] as L.LatLngTuple);

    const valid = validateBoundary(boundary) === null;
    if (valid) drawOutsideBorder(layer, latLngs);

    // 3+ points = closed shape. 2 points: line. 1: just dot
    const style = valid ? BOUNDARY_STYLE : DRAFT_STYLE;
    const outline =
        latLngs.length >= 3 ? L.polygon(latLngs, style)
        : latLngs.length === 2 ? L.polyline(latLngs, style)
        : null;
    // skips one point
    outline?.addTo(layer);

    // marks points while drawing
    if (showCorners) {
        latLngs.forEach(point => L.circleMarker(point, CORNER_STYLE).addTo(layer));
    }
    return outline;
}

// IMPORTANT: If a change is made in Java, the same one must
// be made here!!!
// BoundaryValidator for frontend checks while editting boundary
// improves UX
const MIN_RADIUS = 50;
const MAX_RADIUS = 5000;
const MIN_POINTS = 3;
const MAX_POINTS = 30;
const MIN_SPAN = 20;
const MAX_SPAN = 10000;
const MIN_AREA = 100;
const EARTH_RADIUS_METERS = 6371000;

// Returns null if the boundary can be saved, otherswise the reason it can't
export function validateBoundary(boundary: GameBoundary | null): string | null {
    if (!boundary) return null;
    if (boundary.type === 'CIRCLE') return validateCircle(boundary.center, boundary.radiusMeters);
    return validatePolygon(boundary.points); 
}

function validateCircle(center: GeoPoint, radiusMeters: number): string | null {
    if (!isValidPoint(center)) return 'Pick a centre point for the circle.';
    if (!Number.isFinite(radiusMeters) || radiusMeters < MIN_RADIUS || radiusMeters > MAX_RADIUS) {
        return `Radius must be between ${MIN_RADIUS} and ${MAX_RADIUS} metres.`;
    }
    return null;
}

function isValidPoint(p: GeoPoint): boolean {
    return !!p && Number.isFinite(p.lat) && Number.isFinite(p.lng)
        && p.lat >= -90 && p.lat <= 90 && p.lng >= -180 && p.lng <= 180;
}

function validatePolygon(points: GeoPoint[]): string | null {
    if (points.length < MIN_POINTS) return `A play area needs at lesat ${MIN_POINTS} points.`;
    if (points.length > MAX_POINTS) return `A play area must have at most ${MAX_POINTS} points.`;
    if (!points.every(isValidPoint)) return "A point isnt in a valid location. ";

    let maxSpan = 0;
    for (let i = 0; i < points.length; i++ ){
        for (let j = i + 1; j < points.length; j++) {
            maxSpan = Math.max(maxSpan, distanceMeters(points[i], points[j]));
        }
    }
    if (maxSpan < MIN_SPAN) return `The play area is too small. Make it at least ${MIN_SPAN} metres across.`;
    if (maxSpan > MAX_SPAN) return `The play area is too large. Make it at most ${MAX_SPAN}  metres across.`;

    if (hasCrossingEdges(points)) return ' The edges of the play area cross each other.';
    if (areaSquareMeters(points) < MIN_AREA) return 'The play area is too thin. Spread the points out more.';

    return null;
}

//Haversine
function distanceMeters(a: GeoPoint, b: GeoPoint): number {
    const toRad = (degrees: number) => (degrees * Math.PI) / 180;
    const dLat = toRad(b.lat - a.lat);
    const dLng = toRad(b.lng - a.lng);
    const h = Math.sin(dLat / 2) ** 2
        + Math.cos(toRad(a.lat)) * Math.cos(toRad(b.lat)) * Math.sin(dLng / 2) ** 2;
    return 2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(h));
}

function hasCrossingEdges(points: GeoPoint[]): boolean {
    const n = points.length;
    for (let i = 0; i < n; i++) {
        for (let j = i + 1; j < n; j++) {
            const neighbours = j === i + 1 || (i === 0 && j === n - 1);
            if (neighbours ) continue;
            if (segmentsCross(points[i], points[(i + 1) % n], points[j], points[(j + 1) % n])) {
                return true;
            }
        }
    }
    return false;
}

function segmentsCross(a1: GeoPoint, a2: GeoPoint, b1: GeoPoint, b2: GeoPoint): boolean {
    const d1 = side(b1, b2, a1);
    const d2 = side(b1, b2, a2);
    const d3 = side(a1, a2, b1);
    const d4 = side(a1, a2, b2);
    const aStraddlesB = (d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0);
    const bStraddlesA = (d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0);
    return aStraddlesB && bStraddlesA;
}


function side(from:GeoPoint, to: GeoPoint, p: GeoPoint): number {
    return (to.lng - from.lng) * (p.lat - from.lat) - (to.lat - from.lat) * (p.lng - from.lng);
}


//shoelaace formula
function areaSquareMeters(points: GeoPoint[]): number {
    const origin = points[0];
    const metersPerDegreeLng = METERS_PER_DEGREE_LAT * Math.cos((origin.lat * Math.PI) / 180);
    let sum = 0;

    for (let i = 0; i < points.length; i++) {
        const a = points[i];
        const b = points[(i + 1) % points.length];
        const ax = (a.lng - origin.lng) * metersPerDegreeLng;
        const ay = (a.lat - origin.lat) * METERS_PER_DEGREE_LAT;
        const bx = (b.lng - origin.lng) * metersPerDegreeLng;
        const by = (b.lat - origin.lat) * METERS_PER_DEGREE_LAT;
        sum += ax * by - bx * ay;
    }
    return Math.abs(sum) / 2;
}
