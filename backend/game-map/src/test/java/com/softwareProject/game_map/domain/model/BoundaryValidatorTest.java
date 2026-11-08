package com.softwareProject.game_map.domain.model;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;


class BoundaryValidatorTest {
    // point in galway
    private static final double ORIGIN_LAT = 53.2743;
    private static final double ORIGIN_LNG = -9.0492;

    // a point a some metres north and east of origin.
    private static GeoPoint p (double northMeters, double eastMeters) {
        double lat = ORIGIN_LAT + northMeters / 111320;
        double lng = ORIGIN_LNG + eastMeters / (111320 * Math.cos(Math.toRadians(ORIGIN_LAT)));
        return new GeoPoint(lat, lng);
    }

    @Test 
    void nullBoundaryAllowed() {
        assertNull(BoundaryValidator.validate(null));
    }

    @Test 
    void validCircleAccepted() {
        assertDoesNotThrow(() -> new CircleBoundary(p(0,0), 200));
    }

    @Test 
    void validPolygonAccepted() {
        List<GeoPoint> polygon = List.of(p(0,0),
                                         p(0, 50), 
                                         p(50, 50), 
                                         p(50, 0));
        assertDoesNotThrow(() -> new PolygonBoundary(polygon));
    }

    // Circle tests:
    @Test 
    void circleRadiusTooSmallRejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
            () -> new CircleBoundary(p(0,0), 10));
            assertTrue(e.getMessage().contains("Radius"));
    }

    @Test 
    void circleRadiusTooBigRejected() {
        assertThrows(IllegalArgumentException.class,
            () -> new CircleBoundary(p(0,0), 10000));
    }

    // Polygon tests:
    // Builds a polygon expecting it to fail.
    private static String errorFor(List<GeoPoint> points) {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
            () -> new PolygonBoundary(points));
        return ex.getMessage();
    }

    @Test 
    void polygonWithNotEnoughPointsRejected() {
        String error = errorFor(List.of(p(0,0), p(0,100)));
        assertTrue(error.contains("at least"));
    }

    @Test 
    void polygonWithTooManyPointsRejected() {
        List<GeoPoint> points = new ArrayList<>();
        for (int i = 0; i < 31; i++) {
            double angle = 2 * Math.PI * i / 31;
            points.add(p(200 * Math.sin(angle), 200 * Math.cose(angle)));
        }
        String error = errorFor(points);
        assertTrue(error.contains("at most"));
    }

    @Test 
    void PolygonAreaTooSmallRejected() {
        String error = errorFor(List.of(p(0,0), p(0,10), p(10, 0)));
        assertTrue(error.contains("too small"));
    }

    @Test 
    void polygonAreaTooLargeRejected() {
        String error = errorFor(List.of(p(0, 0), p(0, 12000), p(12000, 0)));
        assertTrue(error.contains("Too large"));
    }

    @Test 
    void polygonCrossingEdgesRejected() {
        String error = errorFor(List.of(p(0, 0), p(100, 100), p(100, 0), p(0, 100)));
        assertTrue(error.contains("cross"));
    }

    @Test 
    void polygonWithPointsInALineRejected() {
        String error = errorFor(List.of(p(0, 0), p(0, 50), p(0, 100)));
        assertTrue(error.contains("thin"));
    }
}
