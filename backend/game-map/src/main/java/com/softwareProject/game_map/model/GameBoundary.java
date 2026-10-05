package com.softwareProject.game_map.model;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @JsonSubTypes.Type(value = CircleBoundary.class, name = "CIRCLE"),
    @JsonSubTypes.Type(value = PolygonBoundary.class, name = "POLYGON")
})

public interface GameBoundary {
    public boolean containsCoordinates(GeoPoint point);
}
