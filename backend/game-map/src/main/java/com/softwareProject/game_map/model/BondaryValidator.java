package com.softwareProject.game_map.model;

import java.util.List;

public class BondaryValidator {
    
    static final double MIN_RADIUS = 50;
    static final double MAX_RADIUS = 5000;

    static final int MIN_POINTS = 3;
    static final int MAX_POINTS = 30;

    static final double MIN_SPAN = 20;
    static final double MAX_SPAN = 10000;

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
        double r = c.getRadius();
        if(r < MIN_RADIUS || r > MAX_RADIUS ){
            return "Radius must be between " + (int) MIN_RADIUS + " and " + MAX_RADIUS + " metres.";
        }
        return null;
    }

    //validates polygone boundaries
    private static String validatePolygon(PolygonBoundary p) {
        List<GeoPoint> pointList = p.getPoints();
        if (pointList == null || pointList.size() < MIN_POINTS){
            return "A play area needs at least " + MIN_POINTS + " points.";
        }
        if (pointList.size() > MAX_POINTS) return "A play area must have at most " + MAX_POINTS + " corners";

        for (GeoPoint pnt : pointList) {
            if (!isValidPoint(pnt)){
                return "A point isn't in a valid location";
            }
        }
        return null;
    }

    //helper to check points have valid lat and lng
    private static boolean isValidPoint(GeoPoint pt){
        return pt != null
            && pt.getLat() >= -90 && pt.getLat() <= 90
            && pt.getLng() >= -180 && pt.getLng() <= 180;
    }
}
