package com.softwareProject.vantage.adapters.serialization;

import com.softwareProject.vantage.domain.model.GeoPoint;
import org.springframework.boot.jackson.JacksonMixin;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

@JacksonMixin(GeoPoint.class)
abstract class GeoPointMixin {
    @JsonCreator
    GeoPointMixin(@JsonProperty("lat") double lat, @JsonProperty("lng") double lng) {}
}
