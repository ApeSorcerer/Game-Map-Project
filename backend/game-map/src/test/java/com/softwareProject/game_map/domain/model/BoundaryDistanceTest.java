package com.softwareProject.game_map.domain.model;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.jdbc.Sql;

import java.util.List;
import static org.junit.jupiter.api.Assertions.*;


public class BoundaryDistanceTest {
    // point in galway
    private static final double ORIGIN_LAT = 53.2743;
    private static final double ORIGIN_LNG = -9.0492;

    private static final double TOLERANCE = 1.0;

    // a point a some metres north and east of origin.
    private static GeoPoint p (double northMeters, double eastMeters) {
        double lat = ORIGIN_LAT + northMeters / 111320;
        double lng = ORIGIN_LNG + eastMeters / (111320 * Math.cos(Math.toRadians(ORIGIN_LAT)));
        return new GeoPoint(lat, lng);
    }

    // Circle and square boundary.
    private static final CircleBoundary CIRCLE = new CircleBoundary(p(0,0), 200);
    private static final PolygonBoundary SQUARE = new PolygonBoundary(List.of(
        p(0,0), p(0,100), 
        p(100, 100), p(100, 0)
    ));  

    // L shape
    private static final PolygonBoundary L_SHAPE = new PolygonBoundary(List.of(
        p(0, 0), p(0, 30), 
        p(10, 30), p(10, 10), 
        p(30, 10), p(30, 0)
    ));

    //  Circle checks, centre, inside, and outside.
    @Test 
    void circleCentreInside() {
        assertEquals(-200, CIRCLE.signedDistanceMeters(p(0,0)), TOLERANCE);
    }

    @Test 
    void pointInsideCircleIsNegative() {
        assertEquals(-50, CIRCLE.signedDistanceMeters(p(150, 0)), TOLERANCE);
    }

    @Test 
    void pointOutsideCircleIsPositive(){
        assertEquals(50, CIRCLE.signedDistanceMeters(p(250, 0)), TOLERANCE);
    }

    // Square polygon checks, centre, near edge, and outside.
    @Test 
    void squareCentreIsNegative(){
        assertEquals(-50, SQUARE.signedDistanceMeters(p(50,50)), TOLERANCE);
    }

    @Test 
    void pointNearSquareEdgeIsNegative() {
        assertEquals(-10, SQUARE.signedDistanceMeters(p(10, 50)), TOLERANCE);
    }
    
    @Test 
    void pointOutsideSquareIsPositive() {
        assertEquals(20, SQUARE.signedDistanceMeters(p(-20, 50)), TOLERANCE);
    }

    // L-shape notch and arm.
    @Test 
    void pointInLShapeNotchIsPositive(){
        assertEquals(10, L_SHAPE.signedDistanceMeters(p(20,20)), TOLERANCE);
    }

    @Test 
    void pointInLShapeArmIsNegative() {
        assertEquals(-5, L_SHAPE.signedDistanceMeters(p(15,5)), TOLERANCE);
    }
}
