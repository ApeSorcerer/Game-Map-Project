package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.GeoPoint;

/**
 * One circle of the storm. Inside it is the safe area.
 *
 * @param center       centre of the circle
 * @param radiusMeters radius of the circle in metres
 */
public record Zone(GeoPoint center, double radiusMeters) {
}
