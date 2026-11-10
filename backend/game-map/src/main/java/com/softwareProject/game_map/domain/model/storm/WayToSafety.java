package com.softwareProject.game_map.domain.model.storm;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

// The way back from a point in the storm, in the boundary's local metres. Safe ground is inside both the
// play area and the zone, so the nearest safe point lies on the play area's edge where that is inside the
// zone, or on the zone's edge where that is inside the play area.
final class WayToSafety {
    private static final double TURN = 2 * Math.PI;
    // a centimetre of slack, so a point computed on a circle's edge still counts as on it
    private static final double EDGE_SLACK = 0.01;

    private record Pt(double x, double y) {}

    private record Disk(double x, double y, double r) {
        boolean holds(Pt p) {
            return Math.hypot(p.x - x, p.y - y) <= r + EDGE_SLACK;
        }

        Pt at(double angle) {
            return new Pt(x + r * Math.cos(angle), y + r * Math.sin(angle));
        }
    }

    private WayToSafety() {}

    // {metres, bearing} from (px, py) to the nearest safe point. If the play area and the zone don't
    // overlap, towards whichever of the two is further away.
    static double[] find(BoundaryGeometry g, double px, double py, double zoneX, double zoneY, double zoneR) {
        Pt from = new Pt(px, py);
        Disk zone = new Disk(zoneX, zoneY, zoneR);
        Pt safe = nearestSafe(g, from, zone);
        if (safe != null) {
            return new double[]{distance(from, safe), bearing(from, safe)};
        }
        double outsideZone = distance(from, new Pt(zoneX, zoneY)) - zoneR;
        double outsideArea = -g.clearance(px, py);
        if (outsideArea > outsideZone) {
            Pt target = g.isCircle() ? new Pt(0, 0) : nearestOnPolygonEdge(g, from);
            return new double[]{outsideArea, bearing(from, target)};
        }
        return new double[]{outsideZone, bearing(from, new Pt(zoneX, zoneY))};
    }

    private static Pt nearestSafe(BoundaryGeometry g, Pt from, Disk zone) {
        List<Pt> found = new ArrayList<>();
        if (g.isCircle()) {
            Disk area = new Disk(0, 0, g.circleRadius());
            found.addAll(nearestOnArcs(area, circleCrossings(area, zone), zone::holds, from));
            found.addAll(nearestOnArcs(zone, circleCrossings(zone, area), area::holds, from));
        } else {
            double[] xs = g.xs(), ys = g.ys();
            int n = xs.length;
            List<Double> cuts = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                Pt a = new Pt(xs[i], ys[i]);
                Pt b = new Pt(xs[(i + 1) % n], ys[(i + 1) % n]);
                double[] crossings = lineCrossings(a, b, zone);
                if (crossings == null) continue;
                // the part of this edge inside the zone
                double lo = Math.max(0, crossings[0]);
                double hi = Math.min(1, crossings[1]);
                if (lo <= hi) found.add(nearestOnSegment(along(a, b, lo), along(a, b, hi), from));
                for (double t : crossings) {
                    if (t < 0 || t > 1) continue;
                    Pt p = along(a, b, t);
                    cuts.add(Math.atan2(p.y - zone.y, p.x - zone.x));
                }
            }
            found.addAll(nearestOnArcs(zone, cuts, p -> g.insidePolygon(p.x, p.y), from));
        }
        Pt best = null;
        for (Pt p : found) {
            if (best == null || distance(from, p) < distance(from, best)) best = p;
        }
        return best;
    }

    // Where the line through a and b crosses the disk's edge, as fractions of a-b (first <= second); null if it misses.
    private static double[] lineCrossings(Pt a, Pt b, Disk disk) {
        double dx = b.x - a.x, dy = b.y - a.y;
        double fx = a.x - disk.x, fy = a.y - disk.y;
        double lengthSq = dx * dx + dy * dy;
        double half = fx * dx + fy * dy;
        double discriminant = half * half - lengthSq * (fx * fx + fy * fy - disk.r * disk.r);
        if (lengthSq == 0 || discriminant <= 0) return null;
        double root = Math.sqrt(discriminant);
        return new double[]{(-half - root) / lengthSq, (-half + root) / lengthSq};
    }

    // Angles (around the disk's centre) where its edge crosses the other circle.
    private static List<Double> circleCrossings(Disk disk, Disk other) {
        double dx = other.x - disk.x, dy = other.y - disk.y;
        double d = Math.hypot(dx, dy);
        if (d == 0 || d >= disk.r + other.r || d <= Math.abs(disk.r - other.r)) return List.of();
        double cos = (d * d + disk.r * disk.r - other.r * other.r) / (2 * d * disk.r);
        double spread = Math.acos(Math.max(-1, Math.min(1, cos)));
        double toOther = Math.atan2(dy, dx);
        return List.of(toOther - spread, toOther + spread);
    }

    // Cut the disk's edge at `cuts` (angles) and return, for every piece whose middle passes `keep`,
    // its nearest point to `from`.
    private static List<Pt> nearestOnArcs(Disk disk, List<Double> cuts, Predicate<Pt> keep, Pt from) {
        // the edge comes closest to `from` in the direction from the centre towards it
        double closest = Math.atan2(from.y - disk.y, from.x - disk.x);
        if (cuts.isEmpty()) {
            Pt p = disk.at(closest);
            return keep.test(p) ? List.of(p) : List.of();
        }
        double[] sorted = cuts.stream().mapToDouble(WayToSafety::wrap).sorted().toArray();
        List<Pt> found = new ArrayList<>();
        for (int i = 0; i < sorted.length; i++) {
            double start = sorted[i];
            double end = i + 1 < sorted.length ? sorted[i + 1] : sorted[0] + TURN;
            if (end - start < 1e-9 || !keep.test(disk.at((start + end) / 2))) continue;
            // past the closest angle, distance only grows towards either end of the piece
            double into = wrap(closest - start);
            if (into <= end - start) {
                found.add(disk.at(start + into));
            } else {
                found.add(disk.at(start));
                found.add(disk.at(end));
            }
        }
        return found;
    }

    private static Pt nearestOnPolygonEdge(BoundaryGeometry g, Pt from) {
        double[] xs = g.xs(), ys = g.ys();
        int n = xs.length;
        Pt best = null;
        for (int i = 0; i < n; i++) {
            Pt q = nearestOnSegment(new Pt(xs[i], ys[i]), new Pt(xs[(i + 1) % n], ys[(i + 1) % n]), from);
            if (best == null || distance(from, q) < distance(from, best)) best = q;
        }
        return best;
    }

    private static Pt nearestOnSegment(Pt a, Pt b, Pt p) {
        double dx = b.x - a.x, dy = b.y - a.y;
        double lengthSq = dx * dx + dy * dy;
        double t = lengthSq == 0 ? 0 : Math.max(0, Math.min(1, ((p.x - a.x) * dx + (p.y - a.y) * dy) / lengthSq));
        return along(a, b, t);
    }

    private static Pt along(Pt a, Pt b, double t) {
        return new Pt(a.x + t * (b.x - a.x), a.y + t * (b.y - a.y));
    }

    private static double wrap(double angle) {
        return ((angle % TURN) + TURN) % TURN;
    }

    private static double distance(Pt a, Pt b) {
        return Math.hypot(b.x - a.x, b.y - a.y);
    }

    // compass bearing from a to b: degrees clockwise from north (y), in [0, 360)
    private static double bearing(Pt a, Pt b) {
        return (Math.toDegrees(Math.atan2(b.x - a.x, b.y - a.y)) + 360) % 360;
    }
}
