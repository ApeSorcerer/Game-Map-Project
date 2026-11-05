package com.softwareProject.game_map.model.storm;

import com.softwareProject.game_map.model.GameSettings;
import com.softwareProject.game_map.model.GeoPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

// The storm timeline of one game. Deterministic in (seed, settings, startedAt), so after a restart
// the same plan is rebuilt from the persisted seed and start time.
// Shrinks are generated up front; the moves of the final zone are generated lazily, forever.
public final class StormPlan {
    private static final int SAMPLE_TRIES = 200;
    private static final double PATH_STEP_METRES = 5;
    private static final long MIN_MOVE_MILLIS = 10_000;
    private static final double MAX_GPS_TOLERANCE = 50;
    // never generate moves further than this past the start (keeps a bad clock from eating memory)
    private static final long MAX_PLAN_MILLIS = 7L * 24 * 3600 * 1000;

    private final BoundaryGeometry geometry;
    private final SplittableRandom random; // consumed sequentially, so lazy moves stay deterministic
    private final int totalPhases;
    private final long startedAt;
    private final long movePauseMillis;
    private final double speed;
    private final double finalRadius;
    private final List<StormSegment> segments = new ArrayList<>();
    // centre of the final zone at the end of the last generated segment, local metres
    private double zoneX;
    private double zoneY;

    public static StormPlan create(long seed, GameSettings settings, long startedAtMillis) {
        if (settings == null || !settings.isStormEnabled() || settings.getBoundary() == null) {
            throw new IllegalArgumentException("Storm plan needs storm mode enabled and a boundary");
        }
        return new StormPlan(seed, settings, startedAtMillis);
    }

    private StormPlan(long seed, GameSettings settings, long startedAtMillis) {
        geometry = BoundaryGeometry.of(settings.getBoundary());
        random = new SplittableRandom(seed);
        startedAt = startedAtMillis;
        totalPhases = Math.max(1, settings.getStormPhases());
        double s = settings.getStormSpeedMps();
        speed = Double.isFinite(s) && s > 0 ? s : 1.0;
        movePauseMillis = seconds(settings.getStormMovePauseSeconds());
        long graceMillis = seconds(settings.getStormGraceSeconds());
        long holdMillis = seconds(settings.getStormHoldSeconds());
        long shrinkMillis = seconds(settings.getStormShrinkSeconds());

        // radii: r1 = 0.9 * inscribed, then geometric down to the final radius
        double rMax = 0.9 * geometry.inscribedRadius();
        double fin = settings.getStormFinalRadiusMeters();
        fin = Double.isFinite(fin) && fin > 0 ? Math.min(fin, rMax) : rMax;
        finalRadius = fin;
        int n = totalPhases;
        double[] r = new double[n + 1];
        r[0] = geometry.enclosingRadius();
        r[1] = n == 1 ? fin : rMax;
        for (int k = 2; k <= n; k++) {
            r[k] = r[1] * Math.pow(fin / r[1], (double) (k - 1) / (n - 1));
        }
        r[n] = fin;

        // centres in local metres
        double[] x = new double[n + 1];
        double[] y = new double[n + 1];
        x[0] = geometry.enclosingX();
        y[0] = geometry.enclosingY();
        double[] c1 = firstCentre(r[1]);
        x[1] = c1[0];
        y[1] = c1[1];
        for (int k = 1; k < n; k++) {
            double[] c = nextCentre(x[k], y[k], r[k], r[k + 1]);
            x[k + 1] = c[0];
            y[k + 1] = c[1];
        }
        Circle[] circles = new Circle[n + 1];
        circles[0] = geometry.circle(x[0], y[0], r[0]);
        for (int k = 1; k <= n; k++) {
            circles[k] = geometry.circle(x[k], y[k], r[k]);
        }

        long t = startedAt;
        if (graceMillis > 0) {
            t = add(SegmentKind.GRACE, t, graceMillis, circles[0], circles[0], circles[1], 0);
        }
        for (int k = 1; k <= n; k++) {
            double travel = (r[k - 1] - r[k]) + Math.hypot(x[k - 1] - x[k], y[k - 1] - y[k]);
            long duration = Math.max(shrinkMillis, travelMillis(travel));
            t = add(SegmentKind.SHRINK, t, duration, circles[k - 1], circles[k], circles[k], k);
            if (k < n) {
                t = add(SegmentKind.HOLD, t, holdMillis, circles[k], circles[k], circles[k + 1], k);
            }
        }
        zoneX = x[n];
        zoneY = y[n];
    }

    // ---- public API

    // Segment active at t. Before the start this is the first segment; after the last generated
    // segment, more moves are generated.
    public synchronized StormSegment segmentAt(long tMillis) {
        if (tMillis < startedAt) {
            return segments.get(0);
        }
        long t = Math.min(tMillis, startedAt + MAX_PLAN_MILLIS);
        while (segments.get(segments.size() - 1).endsAt() <= t) {
            addMove();
        }
        // first segment that ends after t (skips zero-length segments)
        int lo = 0, hi = segments.size() - 1;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (segments.get(mid).endsAt() > t) {
                hi = mid;
            } else {
                lo = mid + 1;
            }
        }
        return segments.get(lo);
    }

    public Circle zoneAt(long tMillis) {
        return segmentAt(tMillis).zoneAt(tMillis);
    }

    public int totalPhases() {
        return totalPhases;
    }

    // In the storm: outside the play area or outside the zone, after a GPS tolerance of min(accuracy, 50 m).
    public boolean isInStorm(GeoPoint p, double accuracyMeters, long tMillis) {
        double tolerance = accuracyMeters > 0 ? Math.min(accuracyMeters, MAX_GPS_TOLERANCE) : 0; // NaN -> 0
        if (geometry.clearance(p) < -tolerance) {
            return true;
        }
        Circle zone = zoneAt(tMillis);
        return geometry.distanceMeters(p, zone.center()) - tolerance > zone.radiusMeters();
    }

    public BoundaryGeometry geometry() {
        return geometry;
    }

    // ---- generation

    private long add(SegmentKind kind, long start, long duration, Circle from, Circle to, Circle next, int phase) {
        long end = start + duration;
        segments.add(new StormSegment(segments.size(), kind, start, end, from, to, next, phase));
        return end;
    }

    // MOVE_HOLD then MOVE for the final zone
    private void addMove() {
        StormSegment last = segments.get(segments.size() - 1);
        Circle current = last.to();
        double[] target = moveTarget(zoneX, zoneY, finalRadius);
        Circle next = geometry.circle(target[0], target[1], finalRadius);
        long t = add(SegmentKind.MOVE_HOLD, last.endsAt(), movePauseMillis, current, current, next, totalPhases);
        double distance = Math.hypot(target[0] - zoneX, target[1] - zoneY);
        add(SegmentKind.MOVE, t, Math.max(MIN_MOVE_MILLIS, travelMillis(distance)), current, next, next, totalPhases);
        zoneX = target[0];
        zoneY = target[1];
    }

    // C1: uniform over the bounding box shrunk by r (every valid centre lies in there), clearance >= r
    private double[] firstCentre(double r) {
        double lx = geometry.minX() + r, hx = geometry.maxX() - r;
        double ly = geometry.minY() + r, hy = geometry.maxY() - r;
        if (lx <= hx && ly <= hy) {
            for (int i = 0; i < SAMPLE_TRIES; i++) {
                double x = lx + random.nextDouble() * (hx - lx);
                double y = ly + random.nextDouble() * (hy - ly);
                if (geometry.clearance(x, y) >= r) {
                    return new double[]{x, y};
                }
            }
        }
        return new double[]{geometry.inscribedX(), geometry.inscribedY()};
    }

    // C(k+1): uniform in the disc of radius (rk - r(k+1)) around ck, so it nests inside Ck
    private double[] nextCentre(double cx, double cy, double rk, double rNext) {
        double spread = Math.max(0, rk - rNext);
        for (int i = 0; i < SAMPLE_TRIES; i++) {
            double d = spread * Math.sqrt(random.nextDouble());
            double a = random.nextDouble() * 2 * Math.PI;
            double x = cx + d * Math.cos(a);
            double y = cy + d * Math.sin(a);
            if (geometry.clearance(x, y) >= rNext) {
                return new double[]{x, y};
            }
        }
        return new double[]{cx, cy}; // always valid: clearance(ck) >= rk >= r(k+1)
    }

    // A spot 2r..6r away whose straight path keeps clearance >= r; then 0.5r..2r; then 0.05r..0.5r, for a final
    // zone nearly as big as the play area (it can only shuffle a little); else stay put.
    private double[] moveTarget(double cx, double cy, double r) {
        double[][] ranges = {{2, 6}, {0.5, 2}, {0.05, 0.5}};
        for (double[] range : ranges) {
            for (int i = 0; i < SAMPLE_TRIES; i++) {
                double d = r * (range[0] + random.nextDouble() * (range[1] - range[0]));
                double a = random.nextDouble() * 2 * Math.PI;
                double x = cx + d * Math.cos(a);
                double y = cy + d * Math.sin(a);
                if (geometry.clearance(x, y) >= r && pathClear(cx, cy, x, y, r)) {
                    return new double[]{x, y};
                }
            }
        }
        return new double[]{cx, cy};
    }

    private boolean pathClear(double ax, double ay, double bx, double by, double r) {
        int steps = (int) Math.ceil(Math.hypot(bx - ax, by - ay) / PATH_STEP_METRES);
        for (int i = 1; i < steps; i++) {
            double f = (double) i / steps;
            if (geometry.clearance(ax + (bx - ax) * f, ay + (by - ay) * f) < r) {
                return false;
            }
        }
        return true;
    }

    private long travelMillis(double metres) {
        return (long) Math.ceil(metres / speed * 1000);
    }

    private static long seconds(int s) {
        return Math.max(0, s) * 1000L;
    }
}
