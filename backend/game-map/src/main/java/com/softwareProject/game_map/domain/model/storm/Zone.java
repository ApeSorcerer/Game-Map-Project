package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.GeoPoint;

public record Zone(GeoPoint center, double radiusMeters) {
}
