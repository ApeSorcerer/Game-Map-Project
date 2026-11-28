package com.softwareProject.vantage.domain.model.storm;

import com.softwareProject.vantage.domain.model.GeoPoint;

/**
 * A storm circle.
 *
 * @param center       centre of the circle
 * @param radiusMeters radius in metres
 */
public record Zone(GeoPoint center, double radiusMeters) {
}
