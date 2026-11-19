package com.softwareProject.game_map.domain.model;

import java.util.List;

// Validation called in constructor.
// DDD: can never exist in an invalid state.

public final class PolygonBoundary implements GameBoundary {
    private final List<GeoPoint> points;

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

    public double distanceToEdgeMeters(GeoPoint p, GeoPoint a, GeoPoint b){
        
        final double METERS_PER_DEGREE = 111320;
        double cosLat = Math.cos(Math.toRadians(p.getLat()));

        // Edges ends as metres east (x) and north (y) of the player at (0, 0).
        double ax = (a.getLng() - p.getLng()) * METERS_PER_DEGREE * cosLat;
        double ay = (a.getLat() - p.getLat()) * METERS_PER_DEGREE;
        double bx = (b.getLng() - p.getLng()) * METERS_PER_DEGREE * cosLat;
        double by = (b.getLat() - p.getLat()) * METERS_PER_DEGREE;

        // edges direction, from a to b
        double dx = bx - ax; // magnitude length
        double dy = by - ay; // magnitude length 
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

    public List<GeoPoint> getPoints() {
        return List.copyOf(points);
    }
}
