package com.softwareProject.game_map.domain.model;

import java.util.List;

// IF A RULE IS CHANGED HERE, KEEP FRONTEND lib\boundary.ts
// IN SYNC.

/**
 * Checks wether a boundary is acceptable to save.
 * <p>
 * Rules for a {@link CircleBoundary}: the centre must be a valid point, and the radius
 * must be between 50 m and 5 km.
 * <p>
 * Rules for a {@link PolygonBoundary}: 
 * <ul>
 *  <li> between 3 and 30 valid points</li>
 *  <li> 20 m across to 10 km across, measured between the two furthest points</li>
 *  <li> no crossing edges, (figure of 8)</li>
 *  <li> area of at least 200 square metres (catches very thin play areas).</li>
 * </ul>
 * <p> 
 * The boundary constructors call {@link #validate(GameBoundary)} and throw if it fails,
 * so and invalid boundary can not be created. The frontend repeats these rules in {@code lib/boundary.ts}
 * so the two must be kept in sync.
 */
public class BoundaryValidator {
    
    //distances in metres.
    static final double MIN_RADIUS = 50;
    static final double MAX_RADIUS = 5000;

    static final int MIN_POINTS = 3;
    static final int MAX_POINTS = 30;

    //largest distance between any two points
    static final double MIN_SPAN = 20; // metres
    static final double MAX_SPAN = 10000;

    static final double MIN_AREA = 200; // metres squared

    /**
     * Checks a boundary against the ruls for its shape.
     * 
     * @param boundary the boundary to check. {@code null} means no boundary.
     * @return {@code null} if the boundary is valid, otherwise a message to host explaining why its wrong.
     */
    public static String validate(GameBoundary boundary) {
        if(boundary == null){
            return null;
        }
        if (boundary instanceof CircleBoundary c) {
            return validateCircle(c);
        }
        if (boundary instanceof PolygonBoundary p) {
            return validatePolygon(p);
        }
        return "Unknown boundary type";
    }

    //validates circle boundaries 
    private static String validateCircle(CircleBoundary c) {
        //check center isnt null
        if (!isValidPoint(c.getCenter())){
            return "Pick a centre point for the circle.";
        }

        //check radius is in valid range
        double r = c.getRadiusMeters();
        if(!Double.isFinite(r) || r < MIN_RADIUS || r > MAX_RADIUS ){
            return "Radius must be between " + (int) MIN_RADIUS + " and " + (int) MAX_RADIUS + " metres.";
        }
        return null;
    }

    //validates polygone boundaries
    private static String validatePolygon(PolygonBoundary p) {
        List<GeoPoint> pointList = p.getPoints();
        if (pointList == null || pointList.size() < MIN_POINTS){
            return "A play area needs at least " + MIN_POINTS + " points.";
        }
        if (pointList.size() > MAX_POINTS) return "A play area must have at most " + MAX_POINTS + " points";

        for (GeoPoint pnt : pointList) {
            if (!isValidPoint(pnt)){
                return "A point isn't in a valid location";
            }
        }

        // finds max span (largest distance between any two points).
        // simple boundary size rule for polygons.
        double maxSpan = 0;
        // Double loop compares distances between every point in list to each other.
        for (int i = 0; i < pointList.size(); i++){
            for (int j = i + 1; j < pointList.size(); j++) {
                // Checks distance betweem two points.
                double distance = CircleBoundary.distanceMeters(pointList.get(i), pointList.get(j));
                //compares largest to newest.
                maxSpan = Math.max(maxSpan, distance);
            }
        }
        if (maxSpan < MIN_SPAN) {
            return "The play area is too small.  Make it at least " + (int) MIN_SPAN + " metres across.";
        }
        if (maxSpan > MAX_SPAN) {
            return "The play area is too large.  Make it at most " + (int) MAX_SPAN + " metres across.";
        }

        if (hasCrossingEdges(pointList)) {
            return "The edges of the play area cross eachother.";
        }

        if (areaSquareMeters(pointList) < MIN_AREA) {
            return "The play area is too thin.  Spread the points out more";
        }

        // All checks pass:
        return null;
    }

    //helper to check points have valid lat and lng
    private static boolean isValidPoint(GeoPoint pt){
        return pt != null
            && pt.getLat() >= -90 && pt.getLat() <= 90
            && pt.getLng() >= -180 && pt.getLng() <= 180;
    }


    // Edges cross checking:

    // Checks every pair of edges in the polygon for a crossing.
    // Edge i runs from corner i to corner i+1 (last edge wraps back)
    private static boolean hasCrossingEdges(List<GeoPoint> points) {
        int n = points.size();
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                //Neighbouring edges share a corner, so they always touch so skip
                // List follows tapped order of points, so point 0 and point 1 must be neighbours.
                boolean neighbours = (j == i + 1) || (i == 0 && j == n - 1);
                if (neighbours){
                    continue;
                }

                GeoPoint a1 = points.get(i);
                GeoPoint a2 = points.get((i + 1) % n);
                GeoPoint b1 = points.get(j);
                GeoPoint b2 = points.get((j + 1) % n);

                if (segmentsCross(a1, a2, b1, b2)){
                    return true;
                }

            }
        }
        return false;
    }

    // Do edge A (a1 -> a2) and edge B (b1 -> b2) cross?
    // only if both A's ends are on opposite sides of B's line
    // AND both B's ends are on opposite sides of A's line.
    private static boolean segmentsCross(GeoPoint a1, GeoPoint a2, GeoPoint b1, GeoPoint b2) {
        // Checks if two points of an edge (a1 ,a2) are on opposite sides of another
        // edge (b1, b2).
        double d1 = side(b1, b2, a1);
        double d2 = side(b1, b2, a2);
        // Checks if two points of an edge (b1 ,b2) are on opposite sides of another
        // edge (a1, a2).
        double d3 = side(a1, a2, b1);
        double d4 = side(a1, a2, b2);

        boolean aStraddlesB = (d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0);
        boolean bStraddlesA = (d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0);
        // If both true then edges (a1, a2) and (b1, b2) cross eachother X .
        return aStraddlesB && bStraddlesA;
    }

    // Which side of line (from -> to) is point p on?
    // Positive = left, negative = right, 0 = on the line.
    // x = lng, y = lat
    private static double side(GeoPoint from, GeoPoint to, GeoPoint p) {
        return (to.getLng() - from.getLng()) * (p.getLat() - from.getLat())
              - (to.getLat() - from.getLat()) * (p.getLng() - from.getLng());  
    }

    // Area of polygon 
    private static double areaSquareMeters(List<GeoPoint> points) {
        final double METERS_PER_DEGREE = 111320; // one degree of latitude in metres
        GeoPoint origin = points.get(0); // measure relative to first point.
        // calculates for degress of lat shrinking further away from equator.
        double cosLat = Math.cos(Math.toRadians(origin.getLat())); 
        double sum = 0;
        int size = points.size();

        // Two points converted into metres east and meteres north from the origin.
        for (int i = 0; i < size; i++) {
            GeoPoint a = points.get(i);
            GeoPoint b = points.get((i + 1) % size);

            double ax = (a.getLng() - origin.getLng()) * METERS_PER_DEGREE * cosLat;
            double ay = (a.getLat() - origin.getLat()) * METERS_PER_DEGREE;
            double bx = (b.getLng() - origin.getLng()) * METERS_PER_DEGREE * cosLat;
            double by = (b.getLat() - origin.getLat()) * METERS_PER_DEGREE;

            // The difference of the two squares is twice the the area,
            // origin -> a -> b , 
            sum += ax * by -bx * ay;
        }
        return Math.abs(sum) / 2;
    }
}
