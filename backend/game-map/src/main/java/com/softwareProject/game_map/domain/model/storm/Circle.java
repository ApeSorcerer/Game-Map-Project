package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.GeoPoint;

import java.util.Objects;

// A zone circle. Serialized as {"center":{"lat":..,"lng":..},"radiusMeters":..}
public record Circle(GeoPoint center, double radiusMeters) {

    // GeoPoint has no equals, so compare the centre by value
    @Override
    public boolean equals(Object o) {
        return o instanceof Circle other
                && Double.compare(radiusMeters, other.radiusMeters) == 0
                && Double.compare(center.getLat(), other.center.getLat()) == 0
                && Double.compare(center.getLng(), other.center.getLng()) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(center.getLat(), center.getLng(), radiusMeters);
    }
}
