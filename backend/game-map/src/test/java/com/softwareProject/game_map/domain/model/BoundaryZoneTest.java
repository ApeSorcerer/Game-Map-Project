package com.softwareProject.game_map.domain.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class BoundaryZoneTest {
    // point in galway
    private static final double ORIGIN_LAT = 53.2743;
    private static final double ORIGIN_LNG = -9.0492;

    // a point a some metres north and east of origin.
    private static GeoPoint p (double northMeters, double eastMeters) {
        double lat = ORIGIN_LAT + northMeters / 111320;
        double lng = ORIGIN_LNG + eastMeters / (111320 * Math.cos(Math.toRadians(ORIGIN_LAT)));
        return new GeoPoint(lat, lng);
    }

    private static final CircleBoundary CIRCLE = new CircleBoundary(p(0,0), 200);

    // No boundary play anywhere
    @Test 
    void noBoundaryPlayAnywhere(){
        assertEquals(BoundaryZone.SAFE, BoundaryZone.of(null, p(0,0)));
    }   

    @Test 
    void centreIsSafe() {
        assertEquals(BoundaryZone.SAFE, BoundaryZone.of(CIRCLE, p(0,0)));
    }

    @Test 
    void justOutsideWarningDistanceIsSafe() {
        assertEquals(BoundaryZone.SAFE, BoundaryZone.of(CIRCLE, p(175, 0)));
    }

    @Test 
    void closeToEdgeIsNearEdge() {
        assertEquals(BoundaryZone.NEAR_EDGE, BoundaryZone.of(CIRCLE, p(190, 0)));
    }

    @Test 
    void justOutsideInToleranceIsNearEdge() {
        assertEquals(BoundaryZone.NEAR_EDGE, BoundaryZone.of(CIRCLE, p(205, 0)));
    }

    @Test 
    void outsideToleranceIsOut() {
        assertEquals(BoundaryZone.OUT, BoundaryZone.of(CIRCLE, p(255, 0)));
    }
}
