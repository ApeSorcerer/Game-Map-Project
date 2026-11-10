package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.CircleBoundary;
import com.softwareProject.game_map.domain.model.GameBoundary;
import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.PolygonBoundary;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Random;

// Geometry of the play area in a local flat projection (metres) around the boundary's centroid.
public final class BoundaryGeometry {
    private static final double INSCRIBED_PRECISION = 0.05; // metres
    private static final int INSCRIBED_MAX_CELLS = 200_000;  // a backstop; real play areas need a few thousand

    private final LocalProjection projection;
    private final double circleRadius; // circle boundary: its radius around (0,0); polygon: NaN
    private final double[] xs;         // polygon vertices; null for a circle
    private final double[] ys;
    private final double minX, maxX, minY, maxY;
    private final double inscribedX, inscribedY, inscribedRadius;
    private final double enclosingX, enclosingY, enclosingRadius;

    public static BoundaryGeometry of(GameBoundary boundary) {
        if (boundary instanceof CircleBoundary c) {
            if (c.getCenter() == null || !(c.getRadiusMeters() > 0) || !Double.isFinite(c.getRadiusMeters())) {
                throw new IllegalArgumentException("Circle boundary needs a centre and a positive radius");
            }
            LocalProjection projection = new LocalProjection(c.getCenter().getLat(), c.getCenter().getLng());
            return new BoundaryGeometry(projection, c.getRadiusMeters(), null, null);
        }
        if (boundary instanceof PolygonBoundary p) {
            List<GeoPoint> points = p.getPoints();
            if (points == null || points.size() < 3 || points.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException("Polygon boundary needs at least 3 points");
            }
            // drop a closing point that repeats the first one
            List<GeoPoint> pts = new ArrayList<>(points);
            GeoPoint first = pts.get(0);
            GeoPoint last = pts.get(pts.size() - 1);
            if (pts.size() > 3 && first.getLat() == last.getLat() && first.getLng() == last.getLng()) {
                pts.remove(pts.size() - 1);
            }
            double lat0 = 0, lng0 = 0;
            for (GeoPoint g : pts) {
                lat0 += g.getLat();
                lng0 += g.getLng();
            }
            LocalProjection projection = new LocalProjection(lat0 / pts.size(), lng0 / pts.size());
            double[] xs = new double[pts.size()];
            double[] ys = new double[pts.size()];
            for (int i = 0; i < pts.size(); i++) {
                xs[i] = projection.x(pts.get(i));
                ys[i] = projection.y(pts.get(i));
            }
            return new BoundaryGeometry(projection, Double.NaN, xs, ys);
        }
        throw new IllegalArgumentException("Unsupported boundary: " + boundary);
    }

    private BoundaryGeometry(LocalProjection projection, double circleRadius, double[] xs, double[] ys) {
        this.projection = projection;
        this.circleRadius = circleRadius;
        this.xs = xs;
        this.ys = ys;
        if (xs == null) {
            minX = minY = -circleRadius;
            maxX = maxY = circleRadius;
            inscribedX = inscribedY = 0;
            inscribedRadius = circleRadius;
            enclosingX = enclosingY = 0;
            enclosingRadius = circleRadius;
            return;
        }
        double lx = Double.POSITIVE_INFINITY, hx = Double.NEGATIVE_INFINITY;
        double ly = Double.POSITIVE_INFINITY, hy = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < xs.length; i++) {
            lx = Math.min(lx, xs[i]);
            hx = Math.max(hx, xs[i]);
            ly = Math.min(ly, ys[i]);
            hy = Math.max(hy, ys[i]);
        }
        minX = lx;
        maxX = hx;
        minY = ly;
        maxY = hy;
        double[] in = findInscribed();
        inscribedX = in[0];
        inscribedY = in[1];
        inscribedRadius = in[2];
        double[] en = smallestEnclosing();
        enclosingX = en[0];
        enclosingY = en[1];
        enclosingRadius = en[2];
    }

    // ---- public API

    public double inscribedRadius() {
        return inscribedRadius;
    }

    public GeoPoint inscribedCenter() {
        return projection.toGeo(inscribedX, inscribedY);
    }

    // Smallest circle around the boundary (zone 0)
    public Circle enclosingCircle() {
        return new Circle(projection.toGeo(enclosingX, enclosingY), enclosingRadius);
    }

    // Distance to the boundary edge: positive inside, negative outside.
    public double clearance(GeoPoint p) {
        return clearance(projection.x(p), projection.y(p));
    }

    // Distance in metres between two points, in this projection
    public double distanceMeters(GeoPoint a, GeoPoint b) {
        return Math.hypot(projection.x(a) - projection.x(b), projection.y(a) - projection.y(b));
    }

    // ---- package-private helpers in local metres

    double clearance(double x, double y) {
        if (xs == null) {
            return circleRadius - Math.hypot(x, y);
        }
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0, j = xs.length - 1; i < xs.length; j = i++) {
            best = Math.min(best, segmentDistance(x, y, xs[i], ys[i], xs[j], ys[j]));
        }
        return insidePolygon(x, y) ? best : -best;
    }

    // even-odd ray cast to the east, same as PolygonBoundary
    boolean insidePolygon(double x, double y) {
        boolean inside = false;
        for (int i = 0, j = xs.length - 1; i < xs.length; j = i++) {
            double ax = xs[i], ay = ys[i], bx = xs[j], by = ys[j];
            if ((ay > y) != (by > y) && x < (bx - ax) * (y - ay) / (by - ay) + ax) {
                inside = !inside;
            }
        }
        return inside;
    }

    boolean isCircle() {
        return xs == null;
    }

    // circle boundary only; its centre is (0, 0)
    double circleRadius() {
        return circleRadius;
    }

    // polygon vertices, polygon only; callers must not change them
    double[] xs() { return xs; }
    double[] ys() { return ys; }

    double x(GeoPoint p) {
        return projection.x(p);
    }

    double y(GeoPoint p) {
        return projection.y(p);
    }

    GeoPoint toGeo(double x, double y) {
        return projection.toGeo(x, y);
    }

    Circle circle(double x, double y, double radius) {
        return new Circle(projection.toGeo(x, y), radius);
    }

    double minX() { return minX; }
    double maxX() { return maxX; }
    double minY() { return minY; }
    double maxY() { return maxY; }
    double inscribedX() { return inscribedX; }
    double inscribedY() { return inscribedY; }
    double enclosingX() { return enclosingX; }
    double enclosingY() { return enclosingY; }
    double enclosingRadius() { return enclosingRadius; }

    // ---- polygon maths

    private static double segmentDistance(double px, double py, double ax, double ay, double bx, double by) {
        double dx = bx - ax, dy = by - ay;
        double len2 = dx * dx + dy * dy;
        double t = len2 == 0 ? 0 : ((px - ax) * dx + (py - ay) * dy) / len2;
        t = Math.max(0, Math.min(1, t));
        return Math.hypot(px - (ax + t * dx), py - (ay + t * dy));
    }

    // Polylabel (as in Mapbox's polylabel): cover the bounding box with square cells and keep splitting any cell
    // that could still hold a better centre than the best found, i.e. whose middle's clearance plus half its
    // diagonal beats the best by more than INSCRIBED_PRECISION. A thin arm can't be missed: the cell over it keeps
    // a high bound until it is split down to the arm's width.
    private double[] findInscribed() {
        double width = maxX - minX, height = maxY - minY;
        double size = Math.min(width, height);
        if (!(size > 0)) {
            return new double[]{0, 0, 0};
        }
        PriorityQueue<double[]> cells = new PriorityQueue<>((a, b) -> Double.compare(b[4], a[4]));
        for (double x = minX; x < maxX; x += size) {
            for (double y = minY; y < maxY; y += size) {
                cells.add(cell(x + size / 2, y + size / 2, size / 2));
            }
        }
        // start from the vertex centroid (the projection's origin) or the box's middle, whichever is deeper
        double[] best = cell(0, 0, 0);
        double[] middle = cell(minX + width / 2, minY + height / 2, 0);
        if (middle[3] > best[3]) best = middle;
        for (int visited = 0; !cells.isEmpty() && visited < INSCRIBED_MAX_CELLS; visited++) {
            double[] c = cells.poll();
            if (c[3] > best[3]) best = c;
            if (c[4] - best[3] <= INSCRIBED_PRECISION) break; // the queue is ordered by bound: nothing better is left
            double h = c[2] / 2;
            cells.add(cell(c[0] - h, c[1] - h, h));
            cells.add(cell(c[0] + h, c[1] - h, h));
            cells.add(cell(c[0] - h, c[1] + h, h));
            cells.add(cell(c[0] + h, c[1] + h, h));
        }
        return new double[]{best[0], best[1], Math.max(0, best[3])};
    }

    // {x, y, half size, clearance at the middle, best clearance anywhere in the cell}
    private double[] cell(double x, double y, double half) {
        double d = clearance(x, y);
        return new double[]{x, y, half, d, d + half * Math.sqrt(2)};
    }

    // Incremental smallest enclosing circle of the vertices (Welzl style), fixed shuffle so it is deterministic.
    private double[] smallestEnclosing() {
        int n = xs.length;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        Collections.shuffle(Arrays.asList(order), new Random(0));
        double[] px = new double[n], py = new double[n];
        for (int i = 0; i < n; i++) {
            px[i] = xs[order[i]];
            py[i] = ys[order[i]];
        }
        double[] c = {px[0], py[0], 0};
        for (int i = 1; i < n; i++) {
            if (contains(c, px[i], py[i])) continue;
            c = new double[]{px[i], py[i], 0};
            for (int j = 0; j < i; j++) {
                if (contains(c, px[j], py[j])) continue;
                c = twoPoint(px[i], py[i], px[j], py[j]);
                for (int k = 0; k < j; k++) {
                    if (contains(c, px[k], py[k])) continue;
                    c = threePoint(px[i], py[i], px[j], py[j], px[k], py[k]);
                }
            }
        }
        // tiny margin against rounding
        c[2] += 1e-6;
        return c;
    }

    private static boolean contains(double[] c, double x, double y) {
        return Math.hypot(x - c[0], y - c[1]) <= c[2] + 1e-7;
    }

    private static double[] twoPoint(double ax, double ay, double bx, double by) {
        return new double[]{(ax + bx) / 2, (ay + by) / 2, Math.hypot(ax - bx, ay - by) / 2};
    }

    private static double[] threePoint(double ax, double ay, double bx, double by, double cx, double cy) {
        double d = 2 * (ax * (by - cy) + bx * (cy - ay) + cx * (ay - by));
        if (Math.abs(d) < 1e-12) {
            // collinear: circle over the farthest pair
            double[] ab = twoPoint(ax, ay, bx, by);
            double[] ac = twoPoint(ax, ay, cx, cy);
            double[] bc = twoPoint(bx, by, cx, cy);
            double[] best = ab[2] >= ac[2] ? ab : ac;
            return best[2] >= bc[2] ? best : bc;
        }
        double a2 = ax * ax + ay * ay, b2 = bx * bx + by * by, c2 = cx * cx + cy * cy;
        double ux = (a2 * (by - cy) + b2 * (cy - ay) + c2 * (ay - by)) / d;
        double uy = (a2 * (cx - bx) + b2 * (ax - cx) + c2 * (bx - ax)) / d;
        double r = Math.max(Math.hypot(ax - ux, ay - uy), Math.max(Math.hypot(bx - ux, by - uy), Math.hypot(cx - ux, cy - uy)));
        return new double[]{ux, uy, r};
    }
}
