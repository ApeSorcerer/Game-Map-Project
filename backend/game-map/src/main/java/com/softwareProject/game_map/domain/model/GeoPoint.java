package com.softwareProject.game_map.domain.model;

public final class GeoPoint {
    private final double lat;
    private final double lng;

    public GeoPoint(double lat, double lng) {
        if (!Double.isFinite(lat) || lat < -90 || lat > 90
                || !Double.isFinite(lng) || lng < -180 || lng > 180) {
            throw new IllegalArgumentException("Coordinates must be within valid latitude and longitude ranges");
        }
        this.lat = lat;
        this.lng = lng;
    }

    public double getLat() {
        return lat;
    }
    public double getLng(){
        return lng;
    }
}
