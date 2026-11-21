package com.softwareProject.game_map.domain.model;

/* THREE RULES about the players location, in relation to border
    - Safe, inside border nothing to show.
    - Near edge, 20 metres inside edge, and 10 metres outside (tolerance)
        (player gets warning).
    - Outside, more than 10 metres outside, warn player 10s timer
        until location is revealed.
*/

public enum BoundaryZone {
    SAFE, 
    NEAR_EDGE, 
    OUT;

    public static final double WARNING_DISTANCE_METERS = 20;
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
    public static BoundaryZone of(GameBoundary boundary, GeoPoint point){
        if (boundary == null) return SAFE;

        double distance = boundary.signedDistanceMeters(point);
        if (distance > TOLERANCE_METERS) return OUT;
        if (distance > -WARNING_DISTANCE_METERS) return NEAR_EDGE;
        return SAFE;
    }
}