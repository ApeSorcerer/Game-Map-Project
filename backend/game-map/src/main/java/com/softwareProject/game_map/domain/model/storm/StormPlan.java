package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.CircleBoundary;
import com.softwareProject.game_map.domain.model.GameBoundary;
import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.PolygonBoundary;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public record StormPlan(long startedAt, long graceMillis, long holdMillis, long shrinkMillis, List<Zone> zones) {

    private static final double METERS_PER_DEGREE = 111320;
    private static final int TRIES = 20;

    public static StormPlan create(GameBoundary boundary, int phases, double finalRadius,
                                   StormPace pace, long seed, long startedAt) {
        Zone start = startZone(boundary);
        double r0 = start.radiusMeters();
        double last = Math.min(finalRadius, r0 / 2);
        Random random = new Random(seed);

        List<Zone> zones = new ArrayList<>();
        zones.add(start);
        for (int k = 1; k <= phases; k++) {
            Zone prev = zones.get(k - 1);
            double radius = r0 - (r0 - last) * k / phases;
            double slack = prev.radiusMeters() - radius;
            GeoPoint center = prev.center();
            for (int i = 0; i < TRIES; i++) {
                double distance = slack * Math.sqrt(random.nextDouble());
                double angle = random.nextDouble() * 2 * Math.PI;
                GeoPoint p = offset(prev.center(), distance * Math.cos(angle), distance * Math.sin(angle));
                if (boundary.containsCoordinates(p)) {
                    center = p;
                    break;
                }
            }
            zones.add(new Zone(center, radius));
        }
        return new StormPlan(startedAt, pace.graceMillis, pace.holdMillis, pace.shrinkMillis, List.copyOf(zones));
    }

    public Zone zoneAt(long time) {
        long t = time - startedAt - graceMillis;
        if (t <= 0) return zones.get(0);
        int n = zones.size() - 1;
        long step = shrinkMillis + holdMillis;
        if (t / step >= n) return zones.get(n);

        int k = (int) (t / step);
        Zone from = zones.get(k);
        Zone to = zones.get(k + 1);
        long into = t % step;
        if (into >= shrinkMillis) return to;

        double f = (double) into / shrinkMillis;
        GeoPoint center = new GeoPoint(
                lerp(from.center().getLat(), to.center().getLat(), f),
                lerp(from.center().getLng(), to.center().getLng(), f));
        return new Zone(center, lerp(from.radiusMeters(), to.radiusMeters(), f));
    }

    public boolean isInStorm(GameBoundary boundary, GeoPoint p, double accuracy, long time) {
        if (!boundary.containsCoordinates(p)) return true;
        Zone zone = zoneAt(time);
        double tolerance = accuracy > 0 ? Math.min(accuracy, 50) : 0;
        return distanceMeters(zone.center(), p) > zone.radiusMeters() + tolerance;
    }

    private static Zone startZone(GameBoundary boundary) {
        if (boundary instanceof CircleBoundary circle) {
            return new Zone(circle.getCenter(), circle.getRadiusMeters());
        }
        if (boundary instanceof PolygonBoundary polygon) {
            List<GeoPoint> points = polygon.getPoints();
            double minLat = points.stream().mapToDouble(GeoPoint::getLat).min().orElseThrow();
            double maxLat = points.stream().mapToDouble(GeoPoint::getLat).max().orElseThrow();
            double minLng = points.stream().mapToDouble(GeoPoint::getLng).min().orElseThrow();
            double maxLng = points.stream().mapToDouble(GeoPoint::getLng).max().orElseThrow();
            GeoPoint center = new GeoPoint((minLat + maxLat) / 2, (minLng + maxLng) / 2);
            // all four corners are the same distance from the middle
            return new Zone(center, distanceMeters(center, new GeoPoint(maxLat, maxLng)));
        }
        throw new IllegalArgumentException("Unknown boundary type");
    }

    static double distanceMeters(GeoPoint a, GeoPoint b) {
        double north = (b.getLat() - a.getLat()) * METERS_PER_DEGREE;
        double east = (b.getLng() - a.getLng()) * METERS_PER_DEGREE * Math.cos(Math.toRadians(a.getLat()));
        return Math.hypot(north, east);
    }

    private static GeoPoint offset(GeoPoint from, double north, double east) {
        double lat = from.getLat() + north / METERS_PER_DEGREE;
        double lng = from.getLng() + east / (METERS_PER_DEGREE * Math.cos(Math.toRadians(from.getLat())));
        return new GeoPoint(lat, lng);
    }

    private static double lerp(double a, double b, double f) {
        return a + (b - a) * f;
    }
}
