package com.softwareProject.game_map.domain.model.playarea;

import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.PolygonBoundary;
import com.softwareProject.game_map.domain.model.playarea.StrokeShape.MapPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

// Hand-like strokes for the freehand tests, in metres around a fixed origin, sampled like the editor
// samples a finger: one point per 4 screen pixels, at a zoom where the shape is a few hundred pixels across.
final class StrokeFixtures {
    static final double LAT0 = 53.2745;
    static final double LNG0 = -9.049;
    static final double STEP_PX = 4;

    private StrokeFixtures() {}

    // the point x metres east and y metres north of the origin
    static MapPoint at(double x, double y) {
        return new MapPoint(LAT0 + y / StrokeShape.METERS_PER_DEGREE_LAT,
                LNG0 + x / (StrokeShape.METERS_PER_DEGREE_LAT * Math.cos(LAT0 * Math.PI / 180)));
    }

    static double[] local(MapPoint p) {
        StrokeShape.Local l = StrokeShape.toLocal(new MapPoint(LAT0, LNG0), p);
        return new double[] {l.x(), l.y()};
    }

    static List<double[]> local(List<MapPoint> polygon) {
        List<double[]> ring = new ArrayList<>();
        for (MapPoint p : polygon) ring.add(local(p));
        return ring;
    }

    // what the domain says is wrong with these corners as a play area, or null when they make a valid one
    static String problemOf(List<MapPoint> corners) {
        try {
            new PolygonBoundary(corners.stream().map(p -> new GeoPoint(p.lat(), p.lng())).toList());
            return null;
        } catch (IllegalArgumentException problem) {
            return problem.getMessage();
        }
    }

    static List<MapPoint> geo(List<double[]> points) {
        List<MapPoint> out = new ArrayList<>();
        for (double[] p : points) out.add(at(p[0], p[1]));
        return out;
    }

    /** A wobbly round loop, as a polar curve so one lap never crosses itself. */
    static final class Loop {
        final double radius;
        final double[] amp = new double[4];   // shape harmonics 2..5
        final double[] phase = new double[4];
        final double[] jitterAmp = new double[3]; // the hand's small wobble, harmonics 9, 13, 17
        final double[] jitterPhase = new double[3];

        Loop(SplittableRandom random, double radius) {
            this.radius = radius;
            for (int k = 0; k < 4; k++) {
                amp[k] = random.nextDouble(0, 0.12) / (k + 1);
                phase[k] = random.nextDouble(0, 2 * Math.PI);
            }
            for (int k = 0; k < 3; k++) {
                jitterAmp[k] = random.nextDouble(0, 0.006);
                jitterPhase[k] = random.nextDouble(0, 2 * Math.PI);
            }
        }

        // the drawn radius at angle theta (radians), before any drift
        double r(double theta) {
            double f = 1;
            for (int k = 0; k < 4; k++) f += amp[k] * Math.cos((k + 2) * theta + phase[k]);
            int[] freq = {9, 13, 17};
            for (int k = 0; k < 3; k++) f += jitterAmp[k] * Math.cos(freq[k] * theta + jitterPhase[k]);
            return radius * f;
        }

        /**
         * The loop traced from `start` (radians) for a full turn plus `overshoot` (radians, negative to stop
         * short), with the radius drifting by `drift` (a share of the radius) over the overshoot only.
         */
        List<double[]> trace(double start, double overshoot, double drift, boolean clockwise, double screenPx) {
            double step = 2 * radius / screenPx * STEP_PX; // metres between samples
            double sweep = 2 * Math.PI + overshoot;
            List<double[]> points = new ArrayList<>();
            double t = 0;
            while (t <= sweep) {
                double theta = start + (clockwise ? -t : t);
                double extra = t > 2 * Math.PI ? drift * (t - 2 * Math.PI) / overshoot : 0;
                double rr = r(theta) + radius * extra;
                points.add(new double[] {rr * Math.cos(theta), rr * Math.sin(theta)});
                t += step / Math.max(rr, 1);
            }
            return points;
        }

        /** One lap of the loop, closely sampled: the shape the host meant. */
        List<double[]> lap(double start) {
            List<double[]> points = new ArrayList<>();
            for (int i = 0; i < 2000; i++) {
                double theta = start + 2 * Math.PI * i / 2000;
                double rr = r(theta);
                points.add(new double[] {rr * Math.cos(theta), rr * Math.sin(theta)});
            }
            return points;
        }
    }

    /**
     * A closed outline traced by hand: from `startShare` of the way round, on for a whole lap plus
     * `overshootShare` of the perimeter, with a smooth sideways wobble of up to `wobble` metres. Then it
     * runs on `runOn` metres in a straight line in the direction it was last heading.
     */
    static List<double[]> trace(List<double[]> outline, double step, double startShare, double overshootShare,
                                double wobble, double runOn, SplittableRandom random) {
        int n = outline.size();
        double[] along = new double[n + 1];
        for (int i = 0; i < n; i++) along[i + 1] = along[i] + dist(outline.get(i), outline.get((i + 1) % n));
        double perimeter = along[n];
        double w1 = random.nextDouble(0, 2 * Math.PI), w2 = random.nextDouble(0, 2 * Math.PI);
        double f1 = random.nextDouble(3, 8), f2 = random.nextDouble(11, 23);
        List<double[]> points = new ArrayList<>();
        double total = perimeter * (1 + overshootShare);
        double[] heading = {1, 0};
        for (double s = 0; s <= total; s += step) {
            double pos = (startShare * perimeter + s) % perimeter;
            int i = 0;
            while (i < n - 1 && along[i + 1] <= pos) i++;
            double[] a = outline.get(i), b = outline.get((i + 1) % n);
            double len = dist(a, b);
            double u = len == 0 ? 0 : (pos - along[i]) / len;
            double dx = (b[0] - a[0]) / len, dy = (b[1] - a[1]) / len;
            heading = new double[] {dx, dy};
            double side = wobble * (0.6 * Math.sin(f1 * 2 * Math.PI * s / perimeter + w1)
                    + 0.4 * Math.sin(f2 * 2 * Math.PI * s / perimeter + w2));
            points.add(new double[] {a[0] + u * (b[0] - a[0]) - dy * side, a[1] + u * (b[1] - a[1]) + dx * side});
        }
        double[] last = points.get(points.size() - 1);
        for (double s = step; s <= runOn; s += step) {
            points.add(new double[] {last[0] + heading[0] * s, last[1] + heading[1] * s});
        }
        return points;
    }

    /** A long thin strip bent into a bow, with round ends, as a closely sampled outline. */
    static List<double[]> bowedStrip(double length, double width, double bow, double turn) {
        int m = 200;
        List<double[]> left = new ArrayList<>(), right = new ArrayList<>();
        double[][] centre = new double[m + 1][];
        double[][] normal = new double[m + 1][];
        for (int i = 0; i <= m; i++) {
            double t = (double) i / m;
            centre[i] = new double[] {(t - 0.5) * length, bow * (1 - (2 * t - 1) * (2 * t - 1))};
            // slope of the parabola, turned a quarter to the left
            double dx = length, dy = bow * -4 * (2 * t - 1);
            double len = Math.hypot(dx, dy);
            normal[i] = new double[] {-dy / len, dx / len};
        }
        double h = width / 2;
        for (int i = 0; i <= m; i++) right.add(new double[] {centre[i][0] - normal[i][0] * h, centre[i][1] - normal[i][1] * h});
        for (int i = m; i >= 0; i--) left.add(new double[] {centre[i][0] + normal[i][0] * h, centre[i][1] + normal[i][1] * h});
        List<double[]> outline = new ArrayList<>(right);
        addCap(outline, centre[m], new double[] {-normal[m][0], -normal[m][1]}, h);
        outline.addAll(left);
        addCap(outline, centre[0], normal[0], h);
        return rotate(outline, turn);
    }

    // a half circle round an end of the strip, anticlockwise from the side in direction `from` to the other
    private static void addCap(List<double[]> outline, double[] c, double[] from, double h) {
        double base = Math.atan2(from[1], from[0]);
        for (int k = 1; k < 12; k++) {
            double angle = base + Math.PI * k / 12;
            outline.add(new double[] {c[0] + h * Math.cos(angle), c[1] + h * Math.sin(angle)});
        }
    }

    static List<double[]> rotate(List<double[]> points, double turn) {
        double cos = Math.cos(turn), sin = Math.sin(turn);
        List<double[]> out = new ArrayList<>();
        for (double[] p : points) out.add(new double[] {p[0] * cos - p[1] * sin, p[0] * sin + p[1] * cos});
        return out;
    }

    /** The stroke up to where, in its last tenth, it comes closest to its start: one lap, without the overshoot. */
    static List<double[]> firstLap(List<double[]> stroke) {
        int closest = stroke.size() - 1;
        for (int j = (int) (stroke.size() * 0.9); j < stroke.size(); j++) {
            if (dist(stroke.get(j), stroke.get(0)) < dist(stroke.get(closest), stroke.get(0))) closest = j;
        }
        return stroke.subList(0, closest + 1);
    }

    static double dist(double[] a, double[] b) {
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    static double area(List<double[]> ring) {
        double twice = 0;
        for (int i = 0; i < ring.size(); i++) {
            double[] a = ring.get(i), b = ring.get((i + 1) % ring.size());
            twice += a[0] * b[1] - b[0] * a[1];
        }
        return Math.abs(twice) / 2;
    }

    static double distanceToRing(double[] p, List<double[]> ring) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i < ring.size(); i++) {
            double[] a = ring.get(i), b = ring.get((i + 1) % ring.size());
            double dx = b[0] - a[0], dy = b[1] - a[1];
            double lengthSq = dx * dx + dy * dy;
            double t = lengthSq == 0 ? 0 : Math.max(0, Math.min(1, ((p[0] - a[0]) * dx + (p[1] - a[1]) * dy) / lengthSq));
            best = Math.min(best, Math.hypot(a[0] + t * dx - p[0], a[1] + t * dy - p[1]));
        }
        return best;
    }

    static boolean inside(double[] p, List<double[]> ring) {
        boolean in = false;
        for (int i = 0, j = ring.size() - 1; i < ring.size(); j = i++) {
            double[] a = ring.get(i), b = ring.get(j);
            if ((a[1] > p[1]) != (b[1] > p[1]) && p[0] < (b[0] - a[0]) * (p[1] - a[1]) / (b[1] - a[1]) + a[0]) in = !in;
        }
        return in;
    }
}
