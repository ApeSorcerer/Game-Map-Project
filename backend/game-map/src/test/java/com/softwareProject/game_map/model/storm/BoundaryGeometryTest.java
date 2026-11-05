package com.softwareProject.game_map.model.storm;

import com.softwareProject.game_map.model.CircleBoundary;
import com.softwareProject.game_map.model.GameBoundary;
import com.softwareProject.game_map.model.GeoPoint;
import com.softwareProject.game_map.model.PolygonBoundary;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

class BoundaryGeometryTest {
    static final double LAT0 = 52.09;
    static final double LNG0 = 5.12;

    // point at (x east, y north) metres from the test origin
    static GeoPoint at(double x, double y) {
        return new GeoPoint(LAT0 + y / LocalProjection.METRES_PER_DEGREE,
                LNG0 + x / (Math.cos(Math.toRadians(LAT0)) * LocalProjection.METRES_PER_DEGREE));
    }

    static CircleBoundary circle(double radius) {
        CircleBoundary c = new CircleBoundary();
        c.setCenter(at(0, 0));
        c.setRadiusMeters(radius);
        return c;
    }

    static PolygonBoundary polygon(double... xy) {
        List<GeoPoint> pts = new ArrayList<>();
        for (int i = 0; i < xy.length; i += 2) {
            pts.add(at(xy[i], xy[i + 1]));
        }
        PolygonBoundary p = new PolygonBoundary();
        p.setPoints(pts);
        return p;
    }

    static PolygonBoundary square() {
        return polygon(-500, -500, 500, -500, 500, 500, -500, 500);
    }

    // equilateral triangle, side 1200 m
    static PolygonBoundary triangle() {
        double h = 1200 * Math.sqrt(3) / 2;
        return polygon(-600, 0, 600, 0, 0, h);
    }

    // L-shape with 300 m wide arms, 800 m long
    static PolygonBoundary lShape() {
        return polygon(0, 0, 800, 0, 800, 300, 300, 300, 300, 800, 0, 800);
    }

    // concave arrow pointing east
    static PolygonBoundary arrow() {
        return polygon(0, 100, 500, 100, 500, 350, 900, 0, 500, -350, 500, -100, 0, -100);
    }

    @Test
    void circleIsExact() {
        BoundaryGeometry g = BoundaryGeometry.of(circle(500));
        assertEquals(500, g.inscribedRadius());
        assertEquals(0, g.distanceMeters(g.inscribedCenter(), at(0, 0)), 1e-6);
        assertEquals(500, g.enclosingCircle().radiusMeters());
        assertEquals(500, g.clearance(at(0, 0)), 1e-6);
        assertEquals(300, g.clearance(at(200, 0)), 1e-6);
        assertEquals(-100, g.clearance(at(0, -600)), 1e-6);
    }

    @Test
    void squareInscribedIsHalfSide() {
        BoundaryGeometry g = BoundaryGeometry.of(square());
        assertEquals(500, g.inscribedRadius(), 1.0);
        assertEquals(0, g.distanceMeters(g.inscribedCenter(), at(0, 0)), 2.0);
        assertEquals(500, g.clearance(at(0, 0)), 1e-6);
        assertEquals(100, g.clearance(at(400, 0)), 1e-6);
        assertEquals(-100, g.clearance(at(600, 0)), 1e-6);
        assertEquals(-Math.hypot(100, 100), g.clearance(at(600, 600)), 1e-6);
        assertEquals(500 * Math.sqrt(2), g.enclosingCircle().radiusMeters(), 1e-3);
        assertEquals(0, g.distanceMeters(g.enclosingCircle().center(), at(0, 0)), 1e-3);
    }

    @Test
    void triangleInscribed() {
        BoundaryGeometry g = BoundaryGeometry.of(triangle());
        double expected = 1200 / (2 * Math.sqrt(3));
        assertEquals(expected, g.inscribedRadius(), 1.0);
        assertEquals(0, g.distanceMeters(g.inscribedCenter(), at(0, expected)), 2.0);
        // equilateral: circumradius = side / sqrt(3); the geometry projects around the centroid,
        // not the test origin, so allow a few cm
        assertEquals(1200 / Math.sqrt(3), g.enclosingCircle().radiusMeters(), 0.1);
    }

    @Test
    void lShapeInscribedTouchesInnerCorner() {
        BoundaryGeometry g = BoundaryGeometry.of(lShape());
        // circle tangent to x=0, y=0 and the reflex vertex (300,300): r = 300*sqrt2 / (1 + sqrt2)
        double expected = 300 * Math.sqrt(2) / (1 + Math.sqrt(2));
        assertEquals(expected, g.inscribedRadius(), 1.0);
        assertEquals(g.inscribedRadius(), g.clearance(g.inscribedCenter()), 1e-6);
        // in the missing corner: 200 m from both inner edges
        assertEquals(-200, g.clearance(at(500, 500)), 0.1);
    }

    @Test
    void clearanceSignMatchesContains() {
        GameBoundary[] boundaries = {circle(500), square(), triangle(), lShape(), arrow()};
        SplittableRandom random = new SplittableRandom(1);
        for (GameBoundary b : boundaries) {
            BoundaryGeometry g = BoundaryGeometry.of(b);
            Circle enclosing = g.enclosingCircle();
            for (int i = 0; i < 2000; i++) {
                GeoPoint p = at(random.nextDouble(-1200, 1200), random.nextDouble(-1200, 1200));
                double c = g.clearance(p);
                // CircleBoundary uses haversine (R = 6371 km, ~111195 m/deg) and the projection 111320 m/deg,
                // so they may disagree within ~0.6 m of a 500 m circle's edge
                if (Math.abs(c) > 2) {
                    assertEquals(b.containsCoordinates(p), c > 0, "point " + p.getLat() + "," + p.getLng());
                }
                if (c >= 0) {
                    assertTrue(g.distanceMeters(p, enclosing.center()) <= enclosing.radiusMeters() + 1e-6);
                }
            }
        }
    }

    @Test
    void inscribedIsNotBeatenByRandomPoints() {
        GameBoundary[] boundaries = {square(), triangle(), lShape(), arrow()};
        SplittableRandom random = new SplittableRandom(2);
        for (GameBoundary b : boundaries) {
            BoundaryGeometry g = BoundaryGeometry.of(b);
            for (int i = 0; i < 5000; i++) {
                GeoPoint p = at(random.nextDouble(-1000, 1000), random.nextDouble(-1000, 1100));
                assertTrue(g.clearance(p) <= g.inscribedRadius() + 1e-6);
            }
        }
    }

    @Test
    void enclosingContainsVertices() {
        for (PolygonBoundary b : List.of(square(), triangle(), lShape(), arrow())) {
            BoundaryGeometry g = BoundaryGeometry.of(b);
            Circle c = g.enclosingCircle();
            for (GeoPoint p : b.getPoints()) {
                assertTrue(g.distanceMeters(p, c.center()) <= c.radiusMeters() + 1e-6);
            }
        }
    }

    @Test
    void rejectsBadBoundaries() {
        assertThrows(IllegalArgumentException.class, () -> BoundaryGeometry.of(null));
        assertThrows(IllegalArgumentException.class, () -> BoundaryGeometry.of(new PolygonBoundary()));
        assertThrows(IllegalArgumentException.class, () -> BoundaryGeometry.of(polygon(0, 0, 10, 0)));
        assertThrows(IllegalArgumentException.class, () -> BoundaryGeometry.of(new CircleBoundary()));
    }
}
