package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.CircleBoundary;
import com.softwareProject.game_map.domain.model.GeoPoint;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Zones the storm shrinks through and the timings between them.
 * The first zone is the play area and every next zone fits inside the previous one.
 * Only the seed and start time are saved, the plan is rebuilt from them.
 *
 * @param startedAt    game start time (epoch ms)
 * @param graceMillis  time before the first shrink (ms)
 * @param holdMillis   time between shrinks (ms)
 * @param shrinkMillis length of one shrink (ms)
 * @param zones        zones from the play area to the final zone
 */
public record StormPlan(long startedAt, long graceMillis, long holdMillis, long shrinkMillis, List<Zone> zones) {

    /** Smallest zone radius in metres, same as the smallest circle boundary. */
    public static final double MIN_RADIUS_METERS = 50;
    private static final double METERS_PER_DEGREE = 111320;

    /**
     * Creates the storm for a circle play area. The final radius is at most half
     * the play area radius and at least {@link #MIN_RADIUS_METERS}.
     *
     * @param boundary    play area, also the first zone
     * @param phases      number of shrinks
     * @param finalRadius final zone radius in metres
     * @param pace        grace, hold and shrink times
     * @param seed        seed for the zone centres
     * @param startedAt   game start time (epoch ms)
     * @return the plan, with phases + 1 zones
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
     * Returns the zone at the given time. During a shrink the zone is
     * interpolated between the two zones.
     *
     * @param time epoch ms
     * @return the current zone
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
     * Returns the zone at the given time as a boundary, used for border alerts.
     *
     * @param time epoch ms
     * @return the current zone as a CircleBoundary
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
