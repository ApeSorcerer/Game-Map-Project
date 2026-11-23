package com.softwareProject.vantage.adapters.serialization;

import com.softwareProject.vantage.domain.model.GeoPoint;
import com.softwareProject.vantage.domain.model.PolygonBoundary;
import org.springframework.boot.jackson.JacksonMixin;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JacksonMixin(PolygonBoundary.class)
abstract class PolygonBoundaryMixin {
    @JsonCreator
    PolygonBoundaryMixin(@JsonProperty("points") List<GeoPoint> points) {}
}
