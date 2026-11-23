package com.softwareProject.game_map.domain.model;

// IF A RULE IS CHANGED HERE, KEEP FRONTEND lib\boundary.ts
// IN SYNC.

/**
 * A circular boundary, defined by a centre GeoPoint and a radius in metres.
 * <p>
 * Validation done by {@link BoundaryValidator}: the radius must be between 50 metres,
 * and 5 kilometres.
 */
public final class CircleBoundary implements GameBoundary {
    private final GeoPoint center;
    private final double radiusMeters;

    /**
     *  Creates the circle boundary.
     * @param center the middle of the boundary.
     * @param radiusMeters the radius from the centre to any edge.
     * @throws IllegalArgumentException if the boundary breaks a rule in {@link BoundaryValidator}.
     */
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

    /**
     * Calculates the distance between two points on the earths surface, using haversine formula.
     * 
     * @param a first point
     * @param b second point
     * @return distance in metres.
     */
    static double distanceMeters(GeoPoint a, GeoPoint b) {
            double radius = 6371000; //earth radius metres
            double dLat = Math.toRadians(b.getLat() - a.getLat()); 
            double dLng = Math.toRadians(b.getLng() - a.getLng());
            double h = Math.pow(Math.sin(dLat / 2), 2) + Math.cos(Math.toRadians(a.getLat()))
                       * Math.cos(Math.toRadians(b.getLat())) * Math.pow(Math.sin(dLng / 2), 2);
            //h = 0 : same point, h = 1: opposite side of sphere
            return 2 * radius * Math.asin(Math.sqrt(h));
    }

    /**
     * Returns the centre of the boundary.
     * @return the centre point
     */
    public GeoPoint getCenter() {
        return center;
    }

    /** 
     * Returns the radius of the boundary.
     * @return the radius from centre to the edge, metres.
     */
    public double getRadiusMeters() {
        return radiusMeters;
    }
}
