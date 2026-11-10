package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.GeoPoint;

// One piece of the storm timeline. Times are epoch ms.
// For GRACE / HOLD / MOVE_HOLD from == to and next is the upcoming circle; for SHRINK / MOVE next == to.
public record StormSegment(int index, SegmentKind kind, long startsAt, long endsAt,
                           Circle from, Circle to, Circle next, int phase) {

    // Linear interpolation from -> to over [startsAt, endsAt], clamped.
    // Lat/lng are interpolated directly, which is fine at the sizes we play on; the longitude goes the short
    // way round, so a zone moving across the 180° meridian doesn't sweep across the globe.
    public Circle zoneAt(long t) {
        double f;
        if (endsAt <= startsAt || t >= endsAt) {
            f = 1;
        } else if (t <= startsAt) {
            f = 0;
        } else {
            f = (double) (t - startsAt) / (endsAt - startsAt);
        }
        GeoPoint a = from.center();
        GeoPoint b = to.center();
        double dLng = LocalProjection.wrap(b.getLng() - a.getLng());
        GeoPoint c = new GeoPoint(a.getLat() + (b.getLat() - a.getLat()) * f,
                LocalProjection.wrap(a.getLng() + dLng * f));
        return new Circle(c, from.radiusMeters() + (to.radiusMeters() - from.radiusMeters()) * f);
    }

    public boolean moving() {
        return kind == SegmentKind.MOVE_HOLD || kind == SegmentKind.MOVE;
    }
}
