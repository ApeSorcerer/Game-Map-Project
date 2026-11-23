package com.softwareProject.game_map.domain.model;

/**
 * A position on earth, as longitude and latitude in degrees.
 * <P>
 * An immutable value object: the constructor rejects coords outside the valid ranges,
 * every {@code GeoPoint} is a real location.
 */

public final class GeoPoint {
    private final double lat;
    private final double lng;

    /**
     * 
     * @param lat latitude in degrees, from -90 to 90.
     * @param lng longitude in degrees, from -180 to 180.
     * @throws IllegalArgumentException if a value is out of range or isnt finite.
     */

    public GeoPoint(double lat, double lng) {
        if (!Double.isFinite(lat) || lat < -90 || lat > 90
                || !Double.isFinite(lng) || lng < -180 || lng > 180) {
            throw new IllegalArgumentException("Coordinates must be within valid latitude and longitude ranges");
        }
        this.lat = lat;
        this.lng = lng;
    }

    /**
     * 
     * @return latitude in degrees.
     */
    public double getLat() {
        return lat;
    }

    /**
     * 
     * @return longitude in degrees.
     */
    public double getLng(){
        return lng;
    }
}
