package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.GeoPoint;

// A zone circle. Serialized as {"center":{"lat":..,"lng":..},"radiusMeters":..}
public record Circle(GeoPoint center, double radiusMeters) {

    // GeoPoint has no equals, so compare the centre by value
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Circle other)) return false;
        if (Double.compare(radiusMeters, other.radiusMeters) != 0) return false;
        if (center == null || other.center == null) return center == other.center;
        return Double.compare(center.getLat(), other.center.getLat()) == 0
                && Double.compare(center.getLng(), other.center.getLng()) == 0;
    }

    @Override
    public int hashCode() {
        if (center == null) return Double.hashCode(radiusMeters);
        int h = Double.hashCode(center.getLat());
        h = 31 * h + Double.hashCode(center.getLng());
        return 31 * h + Double.hashCode(radiusMeters);
    }
}
