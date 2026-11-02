package com.softwareProject.game_map.domain.model;

// Jackson converts java objects into JSON text and back.
// using getters and setters.
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

// shape table for Jackson
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @JsonSubTypes.Type(value = CircleBoundary.class, name = "CIRCLE"),
    @JsonSubTypes.Type(value = PolygonBoundary.class, name = "POLYGON")
})
//allows settings.getBoundary().containsCoodrinates(PlayerPosition)
//  without caring about shape.
public interface GameBoundary {
    public boolean containsCoordinates(GeoPoint point);
}
