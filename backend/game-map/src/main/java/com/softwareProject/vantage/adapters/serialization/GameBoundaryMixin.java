package com.softwareProject.vantage.adapters.serialization;

import com.softwareProject.vantage.domain.model.CircleBoundary;
import com.softwareProject.vantage.domain.model.GameBoundary;
import com.softwareProject.vantage.domain.model.PolygonBoundary;
import org.springframework.boot.jackson.JacksonMixin;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JacksonMixin(GameBoundary.class)
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = CircleBoundary.class, name = "CIRCLE"),
        @JsonSubTypes.Type(value = PolygonBoundary.class, name = "POLYGON")
})
abstract class GameBoundaryMixin {}
