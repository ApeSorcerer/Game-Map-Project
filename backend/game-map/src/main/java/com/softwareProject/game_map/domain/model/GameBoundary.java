package com.softwareProject.game_map.domain.model;

// Allows callers to query a boundary without depending on its concrete shape.
public interface GameBoundary {
    boolean containsCoordinates(GeoPoint point);
    double signedDistanceMeters(GeoPoint point);
}
