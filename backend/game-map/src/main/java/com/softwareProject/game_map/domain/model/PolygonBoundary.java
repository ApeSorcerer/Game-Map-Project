package com.softwareProject.game_map.domain.model;

import java.util.List;

//TODO: Edge cases: null points,
//                  fewer than 3 points,
//                  a player exactly on edge.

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

    public List<GeoPoint> getPoints() {
        return List.copyOf(points);
    }
}
