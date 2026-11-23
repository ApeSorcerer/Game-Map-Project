package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.CircleBoundary;
import com.softwareProject.game_map.domain.model.GeoPoint;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The full course of one storm: the zones it shrinks through and when each shrink happens.
 * <p>
 * The first zone is the circle play area itself. Each next zone is smaller and fits inside the
 * one before it, so the final zone is always inside the play area. The storm waits for the grace
 * period, then shrinks to the next zone, holds, and repeats until it reaches the final zone,
 * where it stays.
 * <p>
 * Only the seed and start time are stored with the room. The plan is rebuilt from them, so the
 * same seed always gives the same zones.
 *
 * @param startedAt    when the game started, in epoch milliseconds
 * @param graceMillis  time before the first shrink
 * @param holdMillis   time the zone holds still between shrinks
 * @param shrinkMillis time one shrink takes
 * @param zones        the zones in order, from the play area to the final zone
 */
public record StormPlan(long startedAt, long graceMillis, long holdMillis, long shrinkMillis, List<Zone> zones) {

    /** Smallest final zone, the same as the smallest circle play area. */
    public static final double MIN_RADIUS_METERS = 50;
    private static final double METERS_PER_DEGREE = 111320;

    /**
     * Builds the storm for a circle play area.
     * <p>
     * Radii go down in equal steps to the final radius, which is clamped to between
     * {@link #MIN_RADIUS_METERS} and half the play area radius so the storm always shrinks.
     *
     * @param boundary    the play area, which is also the first zone
     * @param phases      how many times the storm shrinks
     * @param finalRadius radius of the last zone in metres
     * @param pace        the grace, hold and shrink times
     * @param seed        seed for placing the zones
     * @param startedAt   when the game started, in epoch milliseconds
     * @return the plan with {@code phases + 1} zones
     */
    public static StormPlan create(CircleBoundary boundary, int phases, double finalRadius,
                                   StormPace pace, long seed, long startedAt) {
        double r0 = boundary.getRadiusMeters();
        double last = Math.max(MIN_RADIUS_METERS, Math.min(finalRadius, r0 / 2));
        Random random = new Random(seed);

        List<Zone> zones = new ArrayList<>();
        zones.add(new Zone(boundary.getCenter(), r0));
        for (int k = 1; k <= phases; k++) {
            Zone prev = zones.get(k - 1);
            double radius = r0 - (r0 - last) * k / phases;
            double distance = (prev.radiusMeters() - radius) * Math.sqrt(random.nextDouble());
            double angle = random.nextDouble() * 2 * Math.PI;
            GeoPoint center = offset(prev.center(), distance * Math.cos(angle), distance * Math.sin(angle));
            zones.add(new Zone(center, radius));
        }
        return new StormPlan(startedAt, pace.graceMillis, pace.holdMillis, pace.shrinkMillis, List.copyOf(zones));
    }

    /**
     * The zone at a given time. During a shrink the centre and radius move linearly from one
     * zone to the next.
     *
     * @param time epoch milliseconds
     * @return the zone at that time; the first zone before the grace period ends and the final
     *         zone after the last shrink
     */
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

    /**
     * The zone at a given time as a play area boundary, used in place of the saved play area
     * for border alerts while the storm runs.
     *
     * @param time epoch milliseconds
     * @return the current zone as a circle boundary
     */
    public CircleBoundary boundaryAt(long time) {
        Zone zone = zoneAt(time);
        return new CircleBoundary(zone.center(), zone.radiusMeters());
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
