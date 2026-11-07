package com.softwareProject.game_map.domain.model;
import org.junit.jupiter.api.Test;
import java.util.List;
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
}
