package com.softwareProject.game_map.domain.model;

/**
 * Where a player is, relative to the edge of the boundary, used for border alerts.
 * <p>
 * Uses {@link GameBoundary#signedDistanceMeters(GeoPoint)}:
 * <ul>
 *  <li> {@link #SAFE} - more than {@value #WARNING_DISTANCE_METERS} metres inside the edge.</li>
 *  <li> {@link #NEAR_EDGE} - withing {@value #WARNING_DISTANCE_METERS} metres inside, or up to
 *  {@value #TOLERANCE_METERS} metres outside the border.</li>
 *  <li> {@link #OUT} - more than {@value #TOLERANCE_METERS} metres outside </li>
 * </ul>
 * The tolerance outside the edge allows for GPS inaccuracy, so players
 * near the edge arent incorrectly placed outside the boundary.
 */
public enum BoundaryZone {
    /** Well inside the play area, nothing happens. */
    SAFE, 
    /** Close to the edge on the inside, or outside within tolerance. */
    NEAR_EDGE, 
    /** Fully outside the play area, player is warned and 10 second reveal timer starts. */
    OUT;

    /** How far inside the edge the "near edge" warning gets given. */
    public static final double WARNING_DISTANCE_METERS = 20;
    /** How far outside the edge before counted as outside. */
    public static final double TOLERANCE_METERS = 10;

    /*
        General idea:
        - inside border if you are within 20m of border,
          you get a warning.
        - outside border within 10m, you get warned.
        - outside border and outside 10m tolerance you are
          warned and a 10 second timer starts, 
          at 0, your location is revealed to all players 
          and host is notified. 
    */
   // takes boundary and player geopoint

   /**
    * Works out which zone a point is in for a boundary.
    * 
    * @param boundary the player area, or {@code null} for no boundary (no warnings then).
    * @param point the players location.
    * @return which zone the point is in. (Always safe when no boundary).
    */
    public static BoundaryZone of(GameBoundary boundary, GeoPoint point){
        if (boundary == null) return SAFE;

        double distance = boundary.signedDistanceMeters(point);
        if (distance > TOLERANCE_METERS) return OUT;
        if (distance > -WARNING_DISTANCE_METERS) return NEAR_EDGE;
        return SAFE;
    }
}