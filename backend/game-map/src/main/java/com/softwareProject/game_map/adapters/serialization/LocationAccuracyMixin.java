package com.softwareProject.game_map.adapters.serialization;

import com.softwareProject.game_map.domain.model.LocationAccuracy;
import org.springframework.boot.jackson.JacksonMixin;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

@JacksonMixin(LocationAccuracy.class)
abstract class LocationAccuracyMixin {
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    LocationAccuracyMixin(double meters) {}

    @JsonValue
    abstract double meters();
}
