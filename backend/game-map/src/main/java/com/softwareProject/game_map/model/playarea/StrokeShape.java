package com.softwareProject.game_map.model.playarea;

import com.softwareProject.game_map.model.GeoPoint;
import com.softwareProject.game_map.model.PolygonBoundary;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/**
 * Turns a freehand outline, as the host traced it on the map, into a polygon with few enough corners to
 * edit and save. Ported from the editor's polygonFromStroke (frontend/src/lib/boundary.ts), with the same
 * thresholds. All the work happens in metres east (x) and north (y) of the stroke's first point.
 */
public final class StrokeShape {
    static final double METERS_PER_DEGREE_LAT = 111320;
    // the server's limits (BoundaryValidator): at most 30 corners, at least 20 m across
    static final int POLYGON_POINTS_MAX = 30;
    static final double SPAN_MIN = 20;
    // a freehand outline is simplified to at most this many corners: enough for its shape, few enough to grab
    static final int DRAWN_POINTS_TARGET = 16;
    // The most of a stroke that can be overshoot: a loop carried on for 80° past its start is about 18%,
    // more with a wobble.
    static final double OVERSHOOT_SHARE = 0.25;
    // Drops corners within a couple of metres of the last one kept, e.g. where the end of the stroke met its
    // start. Only that close: in a narrow strip, corners a few metres apart are the strip's ends.
    static final double SAME_CORNER_M = 2;

    private StrokeShape() {}

    /** A point in metres east (x) and north (y) of the stroke's start. */
    record Local(double x, double y) {}

    /**
     * The polygon for a freehand outline, or null when the stroke was too small to be a play area (a tap,
     * a short flick). Corners keep the stroke's longitudes, even past ±180° on one of the map's sideways
     * world copies.
     */
    public static PolygonBoundary polygonFromStroke(List<GeoPoint> stroke) {
        if (stroke == null || stroke.size() < 3) return null;
        GeoPoint origin = stroke.get(0);
        List<Local> projected = new ArrayList<>(stroke.size());
        for (GeoPoint p : stroke) projected.add(toLocal(origin, p));
        List<Local> local = closeLoop(projected);
        double span = spanOf(stroke);
        if (span < SPAN_MIN) return null;
        List<Local> best = bestOutline(local, span);
        if (best == null || best.size() < 3) return null;
        List<GeoPoint> points = new ArrayList<>(best.size());
        for (Local p : best) points.add(offsetPoint(origin, p.y(), p.x()));
        PolygonBoundary polygon = new PolygonBoundary();
        polygon.setPoints(points);
        return polygon;
    }

    /**
     * The polygon moved by whole turns of the globe so its corners' average longitude is between -180° and
     * 180°, as the editor does before saving. A shape drawn on one of the map's sideways world copies has
     * longitudes like 351°; moving it whole keeps it in one piece where wrapping each point wouldn't.
     */
    public static PolygonBoundary onMainWorldCopy(PolygonBoundary polygon) {
        List<GeoPoint> points = polygon.getPoints();
        if (points == null || points.isEmpty()) return polygon;
        double sum = 0;
        for (GeoPoint p : points) sum += p.getLng();
        long turns = Math.round(sum / points.size() / 360);
        if (turns == 0) return polygon;
        List<GeoPoint> moved = new ArrayList<>(points.size());
        for (GeoPoint p : points) moved.add(new GeoPoint(p.getLat(), p.getLng() - 360.0 * turns));
        PolygonBoundary wrapped = new PolygonBoundary();
        wrapped.setPoints(moved);
        return wrapped;
    }

    private record Candidate(List<Local> ring, double tolerance, double error) {}

    // Every outline from barely simplified to very simplified. Each is judged by how far it strays from
    // the drawn line (the simplifying tolerance, at most 3% of the size) and how much area it gains or
    // loses (at most 5%). Take the simplest that's faithful on both with few enough corners to grab; if
    // none is (waves, a narrow strip, the arm of an L), more corners up to the limit; only then loosen.
    private static List<Local> bestOutline(List<Local> local, double span) {
        // A closed loop: start and end are the same corner, so the stroke is split at its farthest point
        // and each half simplified, which keeps that far corner where the host drew it.
        int far = 0;
        for (int i = 1; i < local.size(); i++) {
            if (Math.hypot(local.get(i).x(), local.get(i).y()) > Math.hypot(local.get(far).x(), local.get(far).y())) far = i;
        }
        List<Local> firstHalf = local.subList(0, far + 1);
        List<Local> secondHalf = new ArrayList<>(local.subList(far, local.size()));
        secondHalf.add(local.get(0));

        double drawnArea = localArea(local);
        List<Candidate> candidates = new ArrayList<>();
        for (double tolerance = 0.5; tolerance < span; tolerance *= 1.3) {
            List<Local> first = simplify(firstHalf, tolerance);
            List<Local> second = simplify(secondHalf, tolerance);
            List<Local> joined = new ArrayList<>(first);
            joined.addAll(second.subList(1, Math.max(1, second.size() - 1)));
            List<Local> ring = straighten(tidy(joined), tolerance);
            if (ring.size() < 3) break;
            if (ring.size() <= POLYGON_POINTS_MAX) {
                candidates.add(new Candidate(ring, tolerance, Math.abs(localArea(ring) - drawnArea) / drawnArea));
            }
        }
        // Simplifying a hairpin or a comb can make its sides cross where the drawing didn't. Prefer outlines
        // that don't, if they're still close to the drawing; a crude one could drop a whole arm without a
        // word, where a close one that crosses is shown in red for the host to fix.
        List<Candidate> uncrossed = candidates.stream().filter(c -> !ringCrosses(c.ring()) && c.error() <= 0.1).toList();
        if (!uncrossed.isEmpty()) candidates = uncrossed;

        Candidate best = last(candidates, c -> close(c, span) && graspable(c));
        if (best == null) best = last(candidates, c -> close(c, span));
        if (best == null) best = last(candidates, c -> c.error() <= 0.1 && graspable(c));
        if (best == null) best = last(candidates, c -> c.error() <= 0.1);
        if (best == null) {
            // too intricate to keep that close within the limit: the closest that fits
            for (Candidate c : candidates) if (best == null || c.error() < best.error()) best = c;
        }
        return best == null ? null : best.ring();
    }

    private static boolean close(Candidate c, double span) {
        return c.tolerance() <= span * 0.03 && c.error() <= 0.05;
    }

    private static boolean graspable(Candidate c) {
        return c.ring().size() <= DRAWN_POINTS_TARGET;
    }

    private static Candidate last(List<Candidate> candidates, Predicate<Candidate> keep) {
        for (int i = candidates.size() - 1; i >= 0; i--) if (keep.test(candidates.get(i))) return candidates.get(i);
        return null;
    }

    // ---- closing the loop ----------------------------------------------------------------------------

    // A loop drawn by hand usually runs a little past where it started. Cut it where the end crosses the
    // beginning, so the overshoot doesn't become a hook that crosses the outline.
    static List<Local> closeLoop(List<Local> stroke) {
        int n = stroke.size();
        if (n < 6) return stroke;
        double[] along = new double[n];
        for (int k = 1; k < n; k++) along[k] = along[k - 1] + distance(stroke.get(k), stroke.get(k - 1));
        double total = along[n - 1];

        // the start and the end of the stroke; a crossing in between is the host's own figure, left alone
        int headEnd = (int) Math.floor(n * 0.4);
        int tailStart = (int) Math.ceil(n * 0.6);
        for (int j = tailStart; j < n - 1; j++) {
            for (int i = 0; i < headEnd && i < j - 1; i++) {
                Local at = crossingPoint(stroke.get(j), stroke.get(j + 1), stroke.get(i), stroke.get(i + 1));
                if (at == null) continue;
                // what's cut: the end after the crossing, and the start before it, each read from the crossing
                List<Local> end = stroke.subList(j + 1, n);
                List<Local> start = new ArrayList<>(stroke.subList(0, i + 1));
                Collections.reverse(start);
                if (isShort(total - along[j + 1], total) && isShort(along[i], total) && runsOn(end, at) && runsOn(start, at)) {
                    List<Local> cut = new ArrayList<>(j - i + 1);
                    cut.add(at);
                    cut.addAll(stroke.subList(i + 1, j + 1));
                    return cut;
                }
            }
        }

        // The end can also run on past the start without crossing it. Then stop it where it came closest
        // to the start, if that's close and what follows is overshoot. A stroke that simply ends short of
        // its start is left alone.
        double span = 0;
        for (Local p : stroke) span = Math.max(span, distance(p, stroke.get(0)));
        int closest = -1;
        double closestDistance = span * 0.15;
        for (int j = tailStart; j < n; j++) {
            double d = distance(stroke.get(j), stroke.get(0));
            if (d < closestDistance) {
                closest = j;
                closestDistance = d;
            }
        }
        if (closest == -1) return stroke;
        List<Local> after = stroke.subList(closest, n);
        double endDistance = distance(stroke.get(n - 1), stroke.get(0));
        boolean overshoot = endDistance >= 2 * closestDistance && isShort(total - along[closest], total)
                && runsOn(after, stroke.get(0));
        return overshoot ? new ArrayList<>(stroke.subList(0, closest + 1)) : stroke;
    }

    // a length the overshoot trim may throw away: at most a quarter of the stroke
    private static boolean isShort(double length, double total) {
        return length <= OVERSHOOT_SHARE * total;
    }

    // Overshoot is judged by its shape, not its heading: a short run-on that heads off and doesn't come
    // back. An inlet, a gap or the far side of a strip comes back out again, and a second lobe past a
    // narrow neck is long, so neither is cut off even when it passes close to the start.
    private static boolean runsOn(List<Local> points, Local from) {
        double furthest = 0;
        for (Local p : points) furthest = Math.max(furthest, distance(p, from));
        return points.isEmpty() || distance(points.get(points.size() - 1), from) >= 0.7 * furthest;
    }

    // ---- simplifying ---------------------------------------------------------------------------------

    // Ramer–Douglas–Peucker: the points to keep so nothing strays more than `tolerance`
    static List<Local> simplify(List<Local> points, double tolerance) {
        int n = points.size();
        if (n < 3) return points;
        boolean[] keep = new boolean[n];
        keep[0] = keep[n - 1] = true;
        double toleranceSq = tolerance * tolerance;
        int[] stack = new int[2 * n];
        int top = 0;
        stack[top++] = 0;
        stack[top++] = n - 1;
        while (top > 0) {
            int last = stack[--top];
            int first = stack[--top];
            int worst = -1;
            double worstSq = toleranceSq;
            for (int i = first + 1; i < last; i++) {
                double d = distanceToSegmentSq(points.get(i), points.get(first), points.get(last));
                if (d > worstSq) {
                    worst = i;
                    worstSq = d;
                }
            }
            if (worst != -1) {
                keep[worst] = true;
                stack[top++] = first;
                stack[top++] = worst;
                stack[top++] = worst;
                stack[top++] = last;
            }
        }
        List<Local> kept = new ArrayList<>();
        for (int i = 0; i < n; i++) if (keep[i]) kept.add(points.get(i));
        return kept;
    }

    // Drops corners within SAME_CORNER_M of the last one kept, and at the end those that came back to the first.
    static List<Local> tidy(List<Local> ring) {
        List<Local> spaced = new ArrayList<>();
        for (Local p : ring) {
            if (spaced.isEmpty() || distance(p, spaced.get(spaced.size() - 1)) >= SAME_CORNER_M) spaced.add(p);
        }
        while (spaced.size() > 3 && distance(spaced.get(0), spaced.get(spaced.size() - 1)) < SAME_CORNER_M) {
            spaced.remove(spaced.size() - 1);
        }
        return spaced;
    }

    // Drops corners that sit within `tolerance` of the straight line between their neighbours. The stroke's
    // start and the point split at are always kept by the simplifying, even halfway along a straight edge.
    static List<Local> straighten(List<Local> ring, double tolerance) {
        List<Local> kept = new ArrayList<>(ring);
        for (int i = 0; i < kept.size() && kept.size() > 3; ) {
            Local before = kept.get((i - 1 + kept.size()) % kept.size());
            Local after = kept.get((i + 1) % kept.size());
            if (distanceToSegmentSq(kept.get(i), before, after) < tolerance * tolerance) kept.remove(i);
            else i++;
        }
        return kept;
    }

    // ---- geometry ------------------------------------------------------------------------------------

    // metres east (x) and north (y) of `origin`
    static Local toLocal(GeoPoint origin, GeoPoint p) {
        double metersPerDegreeLng = METERS_PER_DEGREE_LAT * Math.cos((origin.getLat() * Math.PI) / 180);
        return new Local((p.getLng() - origin.getLng()) * metersPerDegreeLng, (p.getLat() - origin.getLat()) * METERS_PER_DEGREE_LAT);
    }

    // the point reached walking `northMeters` north and `eastMeters` east of `from`
    static GeoPoint offsetPoint(GeoPoint from, double northMeters, double eastMeters) {
        double metersPerDegreeLng = METERS_PER_DEGREE_LAT * Math.cos((from.getLat() * Math.PI) / 180);
        return new GeoPoint(from.getLat() + northMeters / METERS_PER_DEGREE_LAT, from.getLng() + eastMeters / metersPerDegreeLng);
    }

    // largest distance between any two points, each pair measured in the first one's local frame
    static double spanOf(List<GeoPoint> points) {
        int n = points.size();
        double[] lngScale = new double[n];
        for (int i = 0; i < n; i++) lngScale[i] = METERS_PER_DEGREE_LAT * Math.cos((points.get(i).getLat() * Math.PI) / 180);
        double spanSq = 0;
        for (int i = 0; i < n; i++) {
            GeoPoint a = points.get(i);
            for (int j = i + 1; j < n; j++) {
                GeoPoint b = points.get(j);
                double x = (b.getLng() - a.getLng()) * lngScale[i];
                double y = (b.getLat() - a.getLat()) * METERS_PER_DEGREE_LAT;
                spanSq = Math.max(spanSq, x * x + y * y);
            }
        }
        return Math.sqrt(spanSq);
    }

    static double distance(Local a, Local b) {
        double dx = a.x() - b.x();
        double dy = a.y() - b.y();
        return Math.sqrt(dx * dx + dy * dy);
    }

    // which side of the line a -> b point p is on: positive left, negative right
    static double side(Local a, Local b, Local p) {
        return (b.x() - a.x()) * (p.y() - a.y()) - (b.y() - a.y()) * (p.x() - a.x());
    }

    // whether two edges cross, as the server checks it: each one's ends are strictly either side of the other
    static boolean segmentsCross(Local a1, Local a2, Local b1, Local b2) {
        double d1 = side(b1, b2, a1), d2 = side(b1, b2, a2), d3 = side(a1, a2, b1), d4 = side(a1, a2, b2);
        return ((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) && ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0));
    }

    // where segment a1–a2 crosses b1–b2 (strictly, as segmentsCross), or null
    static Local crossingPoint(Local a1, Local a2, Local b1, Local b2) {
        if (!segmentsCross(a1, a2, b1, b2)) return null;
        double d1 = side(b1, b2, a1);
        double d2 = side(b1, b2, a2);
        double t = d1 / (d1 - d2);
        return new Local(a1.x() + (a2.x() - a1.x()) * t, a1.y() + (a2.y() - a1.y()) * t);
    }

    static boolean ringCrosses(List<Local> ring) {
        int n = ring.size();
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                if (j == i + 1 || (i == 0 && j == n - 1)) continue; // neighbours share a corner
                if (segmentsCross(ring.get(i), ring.get((i + 1) % n), ring.get(j), ring.get((j + 1) % n))) return true;
            }
        }
        return false;
    }

    // squared distance from p to the segment a–b
    static double distanceToSegmentSq(Local p, Local a, Local b) {
        double dx = b.x() - a.x();
        double dy = b.y() - a.y();
        double lengthSq = dx * dx + dy * dy;
        double t = lengthSq == 0 ? 0 : Math.min(1, Math.max(0, ((p.x() - a.x()) * dx + (p.y() - a.y()) * dy) / lengthSq));
        double ex = a.x() + t * dx - p.x();
        double ey = a.y() + t * dy - p.y();
        return ex * ex + ey * ey;
    }

    // shoelace area of a ring in the local frame, in square metres
    static double localArea(List<Local> ring) {
        double twice = 0;
        for (int i = 0; i < ring.size(); i++) {
            Local a = ring.get(i);
            Local b = ring.get((i + 1) % ring.size());
            twice += a.x() * b.y() - b.x() * a.y();
        }
        return Math.abs(twice) / 2;
    }
}
