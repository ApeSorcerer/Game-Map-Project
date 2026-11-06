package com.softwareProject.game_map.adapters.serialization;

import com.softwareProject.game_map.domain.model.CircleBoundary;
import com.softwareProject.game_map.domain.model.GeoPoint;
import org.springframework.boot.jackson.JacksonMixin;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

@JacksonMixin(CircleBoundary.class)
abstract class CircleBoundaryMixin {
    @JsonCreator
    CircleBoundaryMixin(@JsonProperty("center") GeoPoint center,
                        @JsonProperty("radiusMeters") double radiusMeters) {}
}
