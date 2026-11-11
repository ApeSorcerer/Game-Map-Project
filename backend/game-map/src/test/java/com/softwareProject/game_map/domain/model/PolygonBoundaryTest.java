package com.softwareProject.game_map.domain.model;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;


class PolygonBoundaryTest {
    // point in galway
    private static final double ORIGIN_LAT = 53.2743;
    private static final double ORIGIN_LNG = -9.0492;

    private static GeoPoint p (double northMeters, double eastMeters) {
        double lat = ORIGIN_LAT + northMeters / 111320;
        double lng = ORIGIN_LNG + eastMeters / (111320 * Math.cos(Math.toRadians(ORIGIN_LAT)));
        return new GeoPoint(lat, lng);
    }

    // containsCoordinates test
    // L shape
    private static final PolygonBoundary L_SHAPE = new PolygonBoundary(List.of(
        p(0, 0), p(0, 30), 
        p(10, 30), p(10, 10), 
        p(30, 10), p(30, 0)
    ));
    
    @Test 
    void pointInCornerInside() {
        assertTrue(L_SHAPE.containsCoordinates(p(5,5)));
    }

    @Test 
    void pointInBottomArmInside() {
        assertTrue(L_SHAPE.containsCoordinates(p(5,25)));
    }
    @Test 
    void pointInLeftArmInside() {
        assertTrue(L_SHAPE.containsCoordinates(p(25,5)));
    }
    @Test
    void pointInNotchOutside() {
        assertFalse(L_SHAPE.containsCoordinates(p(20,20)));
    }
    @Test 
    void pointFarAwayOutside() {
        assertFalse(L_SHAPE.containsCoordinates(p(100,100)));
    }

}
