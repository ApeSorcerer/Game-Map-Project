package com.softwareProject.game_map.model.storm;

import com.softwareProject.game_map.model.GeoPoint;

// Flat projection in metres around an origin. Good enough for areas up to ~10 km across.
// x = dLng * cos(lat0) * 111320, y = dLat * 111320
final class LocalProjection {
    static final double METRES_PER_DEGREE = 111320;

    private final double lat0;
    private final double lng0;
    private final double cosLat0;

    LocalProjection(double lat0, double lng0) {
        this.lat0 = lat0;
        this.lng0 = lng0;
        this.cosLat0 = Math.cos(Math.toRadians(lat0));
    }

    double x(GeoPoint p) {
        return (p.getLng() - lng0) * cosLat0 * METRES_PER_DEGREE;
    }

    double y(GeoPoint p) {
        return (p.getLat() - lat0) * METRES_PER_DEGREE;
    }

    GeoPoint toGeo(double x, double y) {
        return new GeoPoint(lat0 + y / METRES_PER_DEGREE, lng0 + x / (cosLat0 * METRES_PER_DEGREE));
    }
}
