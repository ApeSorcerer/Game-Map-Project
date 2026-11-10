package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.GeoPoint;

// Whether a position is in the storm, and if so the way back: metres to the nearest safe point and the
// bearing to it (degrees clockwise from north, [0, 360)). Both are null when safe. Sent as STORM_STATUS's data.
public record StormStatus(boolean inStorm, boolean outsidePlayArea, Double metersToSafety, Double bearing) {
    // GPS is forgiving up to this much, so a wobbly fix at the edge doesn't count as in the storm
    static final double MAX_GPS_TOLERANCE = 50;
    static final StormStatus SAFE = new StormStatus(false, false, null, null);

    // In the storm: outside the play area or outside the zone, by more than min(accuracy, 50 m).
    static StormStatus of(BoundaryGeometry geometry, Circle zone, GeoPoint p, double accuracyMeters) {
        double tolerance = accuracyMeters > 0 ? Math.min(accuracyMeters, MAX_GPS_TOLERANCE) : 0; // NaN -> 0
        boolean outsidePlayArea = geometry.clearance(p) < -tolerance;
        boolean outsideZone = geometry.distanceMeters(p, zone.center()) - tolerance > zone.radiusMeters();
        if (!outsidePlayArea && !outsideZone) {
            return SAFE;
        }
        double[] way = WayToSafety.find(geometry, geometry.x(p), geometry.y(p),
                geometry.x(zone.center()), geometry.y(zone.center()), zone.radiusMeters());
        return new StormStatus(true, outsidePlayArea, way[0], way[1]);
    }
}
