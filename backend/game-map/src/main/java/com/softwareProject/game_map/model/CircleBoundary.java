package com.softwareProject.game_map.model;

public class CircleBoundary implements GameBoundary {
    private GeoPoint center;
    private double radiusMeters;

    public CircleBoundary(){}

    @Override 
    public boolean containsCoordinates(GeoPoint point) {
        return distanceMeters(center, point) <= radiusMeters;
    }

    static double distanceMeters(GeoPoint a, GeoPoint b) {
        //Haversine formula:
            double radius = 6_371_000;
            double dLat = Math.toRadians(b.getLat() - a.getLat());
            double dLng = Math.toRadians(b.getLng() - a.getLng());
            double h = Math.pow(Math.sin(dLat / 2), 2) + Math.cos(Math.toRadians(a.getLat()))
                       * Math.cos(Math.toRadians(b.getLat())) * Math.pow(Math.sin(dLng / 2), 2);
            return 2 * radius * Math.asin(Math.sqrt(h));
    }

    public GeoPoint getCenter() {
        return center;
    }
    public void setCenter(GeoPoint center) {
        this.center = center;
    }

    public double getRadius() {
        return radiusMeters;
    }
    public void setRadius(double radiusMeters){
        this.radiusMeters = radiusMeters;
    }
}
