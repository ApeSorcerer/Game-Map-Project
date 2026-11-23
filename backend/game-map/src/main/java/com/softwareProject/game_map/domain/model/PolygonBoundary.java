package com.softwareProject.game_map.domain.model;

import java.util.List;

/**
 * A play area with edges, defined by corner points in order in a list.
 * <p>
 * Used by square and triangle presets and for custom shapes drawn by the host.
 * The last corner in list joins back to the first to close the shape.  Validated when created,
 * by {@link BoundaryValidator}: 3 to 30 points, 20 metres across to 10 kilometres across,
 * no crossing edges and at least 100 square metres area.
 */

public final class PolygonBoundary implements GameBoundary {
    private final List<GeoPoint> points;

    /**
     * Creates a polygon boundary.
     * 
     * @param points the corners in the order they were placed by the host.
     * @throws IllegalArgumentException if the list or any point is {@code null}, or the shape breaks
     * a rule in {@link BoundaryValidator}.
     */
    public PolygonBoundary(List<GeoPoint> points) {
        if (points == null) throw new IllegalArgumentException("Polygon points are required");
        if (points.stream().anyMatch(java.util.Objects::isNull)) {
            throw new IllegalArgumentException("Polygon points cannot contain null values");
        }
        this.points = List.copyOf(points);
        String error = BoundaryValidator.validate(this);
        if (error != null) throw new IllegalArgumentException(error);
    }

    // Ray casting: draw a line from the point out to the east and count,
    // how many edges it crosses. odd = inside, even = outside.
    @Override public boolean containsCoordinates(GeoPoint point) {
        boolean inside = false;
        for (int i = 0, j = points.size() - 1; i < points.size(); j = i++) {
            GeoPoint a = points.get(i);
            GeoPoint b = points.get(j);
            //First part checks if points (a, b) are both north or both south, if both are true
            // the point (player), could not cross the edge (a, b) laterally.
            // Second part finds longitude where it crosses, then checks its to the right
            // of the player.
            boolean crosses = (a.getLat() > point.getLat()) != (b.getLat() > point.getLat())
                              && point.getLng() < (b.getLng() - a.getLng()) * (point.getLat() - a.getLat())
                              / (b.getLat() - a.getLat()) + a.getLng();
            // Each cross flips boolean.
            if (crosses) {
                inside = !inside;
            }
        }
        return inside;
    }

    // Loops through Points list checking if edges are smaller than nearest.
    // nearest originally set to the max vlue for doubles.
    @Override 
    public double signedDistanceMeters(GeoPoint point) {
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < points.size(); i++) {
            GeoPoint a = points.get(i);
            //Next point in list (loops).
            GeoPoint b = points.get((i + 1) % points.size());
            nearest = Math.min(nearest, distanceToEdgeMeters(point, a, b));
        }
        if (containsCoordinates(point)){
            return -nearest;
        } else {
            return nearest;
        }
    }

    private double distanceToEdgeMeters(GeoPoint p, GeoPoint a, GeoPoint b){
        
        final double METERS_PER_DEGREE = 111320;
        double cosLat = Math.cos(Math.toRadians(p.getLat()));

        // Edges ends as metres east (x) and north (y) of the player at (0, 0).
        double ax = (a.getLng() - p.getLng()) * METERS_PER_DEGREE * cosLat;
        double ay = (a.getLat() - p.getLat()) * METERS_PER_DEGREE;
        double bx = (b.getLng() - p.getLng()) * METERS_PER_DEGREE * cosLat;
        double by = (b.getLat() - p.getLat()) * METERS_PER_DEGREE;

        // edges direction, from a to b
        double dx = bx - ax; // metres east from a to b
        double dy = by - ay; // metres north from a to b
        double lengthSquared = dx * dx + dy * dy;

        // how far along the edge the closest point is
        double t = lengthSquared == 0 ? 0 : -(ax * dx + ay * dy) / lengthSquared;
        t = Math.max(0, Math.min(1, t));

        // The closest point on the edge, relative to the player
        double cx = ax + t * dx;
        double cy = ay + t * dy;

        // Pythagoras theorem for distance
        return Math.sqrt(cx * cx + cy * cy);
    }

    /**
     * Returns the corner points.
     * @return the corners in order, as an immutable copy.
     */
    public List<GeoPoint> getPoints() {
        return List.copyOf(points);
    }
}
