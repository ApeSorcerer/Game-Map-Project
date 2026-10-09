import type { GameBoundary, GeoPoint } from '../types';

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

