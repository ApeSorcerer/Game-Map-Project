package com.softwareProject.game_map.model.storm;

import com.softwareProject.game_map.model.CircleBoundary;
import com.softwareProject.game_map.model.GameBoundary;
import com.softwareProject.game_map.model.GeoPoint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static com.softwareProject.game_map.model.storm.BoundaryGeometryTest.*;
import static com.softwareProject.game_map.model.storm.StormPlanTest.START;
import static com.softwareProject.game_map.model.storm.StormPlanTest.drawnBlob;
import static com.softwareProject.game_map.model.storm.StormPlanTest.settings;
import static org.junit.jupiter.api.Assertions.*;

class StormStatusTest {
    static final double M = 0.01;   // metres
    static final double DEG = 0.01; // degrees

    private static StormStatus status(GameBoundary area, Circle zone, GeoPoint p, double accuracy) {
        return StormStatus.of(BoundaryGeometry.of(area), zone, p, accuracy);
    }

    private static void assertWay(StormStatus s, boolean outsidePlayArea, double meters, double bearing) {
        assertTrue(s.inStorm());
        assertEquals(outsidePlayArea, s.outsidePlayArea());
        assertEquals(meters, s.metersToSafety(), M);
        double off = ((s.bearing() - bearing) % 360 + 540) % 360 - 180; // compare across north
        assertEquals(0, off, DEG, "bearing " + s.bearing());
    }

    @Test
    void outsideACircularZone() {
        Circle zone = new Circle(at(0, 0), 200);
        // south-east of the zone: back to the north-west
        assertWay(status(circle(500), zone, at(300, -300), 0), false, Math.hypot(300, 300) - 200, 315);
        // 40 m out: in the storm without tolerance, safe within a 45 m GPS accuracy
        assertWay(status(circle(500), zone, at(240, 0), 0), false, 40, 270);
        assertEquals(StormStatus.SAFE, status(circle(500), zone, at(240, 0), 45));
        // tolerance is capped at 50 m; a missing or nonsense accuracy gives none
        assertTrue(status(circle(500), zone, at(260, 0), 500).inStorm());
        assertTrue(status(circle(500), zone, at(240, 0), Double.NaN).inStorm());
        assertTrue(status(circle(500), zone, at(240, 0), -40).inStorm());
    }

    @Test
    void acrossThe180Meridian() {
        // a circle centred just west of 180°: a player just east of it is a couple of hundred metres from the middle
        CircleBoundary area = new CircleBoundary();
        area.setCenter(new GeoPoint(0, 179.999));
        area.setRadiusMeters(500);
        Circle zone = new Circle(new GeoPoint(0, 179.999), 500);
        assertEquals(StormStatus.SAFE, status(area, zone, new GeoPoint(0, -179.999), 0));
        // 600 m east of the middle, across the meridian: 100 m out, heading back west
        StormStatus out = status(area, zone, new GeoPoint(0, 179.999 + 600 / 111320.0 - 360), 0);
        assertWay(out, true, 100, 270);
    }

    @Test
    void insideTheZoneButOutsideASquarePlayArea() {
        Circle zone = BoundaryGeometry.of(square()).enclosingCircle(); // zone 0, around the whole square
        assertWay(status(square(), zone, at(600, 100), 0), true, 100, 270);
        assertWay(status(square(), zone, at(-100, -560), 30), true, 60, 0);
    }

    @Test
    void insideThePlayAreaButOutsideTheZone() {
        Circle zone = new Circle(at(200, 200), 100);
        assertWay(status(square(), zone, at(-100, 200), 0), false, 200, 90);
    }

    // The zone pokes out of a circular play area; from up north-east the nearest safe point is the corner of
    // the lens, where the two edges cross at (475, ±sqrt(24375)), straight south of the player.
    @Test
    void lensCornerOfTwoCircles() {
        Circle zone = new Circle(at(600, 0), 200);
        assertWay(status(circle(500), zone, at(475, 400), 0), true, 400 - Math.sqrt(24375), 180);
    }

    // Same with a square: the zone crosses the edge x = 500 at y = ±sqrt(30000).
    @Test
    void lensCornerOfZoneAndPolygon() {
        Circle zone = new Circle(at(600, 0), 200);
        double dx = -150, dy = Math.sqrt(30000) - 300;
        double bearing = Math.toDegrees(Math.atan2(dx, dy)) + 360;
        assertWay(status(square(), zone, at(650, 300), 0), true, Math.hypot(dx, dy), bearing);
    }

    // Not reachable in a real plan, but the client must still get a direction: towards the further shape.
    @Test
    void zoneAndPlayAreaApart() {
        Circle zone = new Circle(at(2000, 0), 100);
        assertWay(status(square(), zone, at(1000, 0), 0), true, 900, 90);
        assertWay(status(square(), zone, at(-700, 0), 0), true, 2600, 90);
        // inside the zone, far outside the play area: back to the area's nearest edge
        assertWay(status(square(), zone, at(2050, 0), 0), true, 1550, 270);
    }

    // On real plans, at random times and places: the way back ends on safe ground (inside both the play
    // area and the zone), no safe point is nearer, and a safe status carries no way.
    @Test
    void wayLeadsToTheNearestSafePoint() {
        GameBoundary[] areas = {circle(500), square(), lShape(), arrow(), drawnBlob()};
        SplittableRandom random = new SplittableRandom(3);
        double[] accuracies = {0, 10, 40, 200, Double.NaN};
        int checked = 0;
        for (GameBoundary area : areas) {
            for (long seed = 0; seed < 6; seed++) {
                StormPlan plan = StormPlan.create(seed, settings(area, 3, StormPace.TEST, 40), START);
                BoundaryGeometry g = plan.geometry();
                // GRACE (zone 0 sticks out of the area), each shrink and hold, and the moving final zone
                for (long t = START; t < START + 240_000; t += 7_000) {
                    Circle zone = plan.zoneAt(t);
                    List<double[]> safe = safeSamples(g, zone, random);
                    for (int i = 0; i < 60; i++) {
                        double x = random.nextDouble(-1200, 1200), y = random.nextDouble(-1200, 1200);
                        double accuracy = accuracies[random.nextInt(accuracies.length)];
                        StormStatus s = plan.statusAt(g.toGeo(x, y), accuracy, t);
                        String ctx = "seed " + seed + " t " + (t - START) + " at " + x + "," + y;
                        if (!s.inStorm()) {
                            assertNull(s.metersToSafety(), ctx);
                            assertNull(s.bearing(), ctx);
                            continue;
                        }
                        checked++;
                        double d = s.metersToSafety(), b = Math.toRadians(s.bearing());
                        assertTrue(s.bearing() >= 0 && s.bearing() < 360, ctx);
                        double tx = x + d * Math.sin(b), ty = y + d * Math.cos(b);
                        assertTrue(g.clearance(tx, ty) >= -0.05, ctx + " target outside the play area");
                        double zx = g.x(zone.center()), zy = g.y(zone.center());
                        assertTrue(Math.hypot(tx - zx, ty - zy) <= zone.radiusMeters() + 0.05, ctx + " target outside the zone");
                        for (double[] q : safe) {
                            assertTrue(Math.hypot(q[0] - x, q[1] - y) >= d - 0.05, ctx + " a nearer safe point exists");
                        }
                    }
                }
            }
        }
        assertTrue(checked > 1000, "only " + checked + " storm positions checked");
    }

    // random points inside both the play area and the zone
    private static List<double[]> safeSamples(BoundaryGeometry g, Circle zone, SplittableRandom random) {
        double zx = g.x(zone.center()), zy = g.y(zone.center()), r = zone.radiusMeters();
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < 400; i++) {
            double x = zx + random.nextDouble(-r, r), y = zy + random.nextDouble(-r, r);
            if (Math.hypot(x - zx, y - zy) <= r && g.clearance(x, y) >= 0) out.add(new double[]{x, y});
        }
        return out;
    }
}
