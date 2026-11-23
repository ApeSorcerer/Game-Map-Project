package com.softwareProject.game_map.domain.model;

/**
 * The play area for the game, players are expected to stay inside.
 * <p>
 * Implemented by {@link CircleBoundary} and {@link PolygonBoundary}
 * Implementations are immutable and are checked by {@link BoundaryValidator} when created.
 */

// Allows callers to query a boundary without depending on its concrete shape.
public interface GameBoundary {
    /**
     * Checks wether a point is inside the play area.
     * @param point the point to check.
     * @return {@code true} if the point is inside the boundary.
     */
    boolean containsCoordinates(GeoPoint point);
    /**
     * Measures how far a point is from the nearest edge of the boundary.
     * @param point the point to measure from
     * @return the distance in metres: negative when the point is inside,
     * positive when it is outside.
     */
    double signedDistanceMeters(GeoPoint point);
}
