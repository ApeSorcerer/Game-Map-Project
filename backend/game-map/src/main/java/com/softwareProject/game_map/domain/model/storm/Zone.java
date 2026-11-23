package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.GeoPoint;

/**
 * One circle of the storm. Players inside it are in the safe zone.
 *
 * @param center       centre of the circle
 * @param radiusMeters radius of the circle in metres
 */
public record Zone(GeoPoint center, double radiusMeters) {
}
