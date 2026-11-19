package com.softwareProject.game_map.domain.model;

// IF A RULE IS CHANGED HERE, KEEP FRONTEND lib\boundary.ts
// IN SYNC.

public final class CircleBoundary implements GameBoundary {
    private final GeoPoint center;
    private final double radiusMeters;

    public CircleBoundary(GeoPoint center, double radiusMeters) {
        this.center = center;
        this.radiusMeters = radiusMeters;
        String error = BoundaryValidator.validate(this);
        if (error != null) throw new IllegalArgumentException(error);
    }

    @Override 
    public boolean containsCoordinates(GeoPoint point) {
        // A point is inside a circle if its distance from the center
        // is no more than the radius.
        return distanceMeters(center, point) <= radiusMeters;
    }

    @Override 
    public double signedDistanceMeters(GeoPoint point) {
        // Distance from the centre minus the radius gives negative distance,
        // inside and positive outside of boundary.
        return distanceMeters(center, point) - radiusMeters;
    }

    //Haversine formula: calculates distance between 2 points on a sphere.
    static double distanceMeters(GeoPoint a, GeoPoint b) {
            double radius = 6371000; //earth radius metres
            double dLat = Math.toRadians(b.getLat() - a.getLat()); 
            double dLng = Math.toRadians(b.getLng() - a.getLng());
            double h = Math.pow(Math.sin(dLat / 2), 2) + Math.cos(Math.toRadians(a.getLat()))
                       * Math.cos(Math.toRadians(b.getLat())) * Math.pow(Math.sin(dLng / 2), 2);
            //h = 0 : same point, h = 1: opposite side of sphere
            return 2 * radius * Math.asin(Math.sqrt(h));
    }

    public GeoPoint getCenter() {
        return center;
    }
    public double getRadiusMeters() {
        return radiusMeters;
    }
}
