package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.CircleBoundary;
import com.softwareProject.game_map.domain.model.GameBoundary;
import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.PolygonBoundary;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StormPlanTest {
    private static final double ORIGIN_LAT = 53.2743;
    private static final double ORIGIN_LNG = -9.0492;

    private static GeoPoint p(double northMeters, double eastMeters) {
        double lat = ORIGIN_LAT + northMeters / 111320;
        double lng = ORIGIN_LNG + eastMeters / (111320 * Math.cos(Math.toRadians(ORIGIN_LAT)));
        return new GeoPoint(lat, lng);
    }

    private static final CircleBoundary CIRCLE = new CircleBoundary(p(0, 0), 1000);
    private static final CircleBoundary SMALL_CIRCLE = new CircleBoundary(p(0, 0), 80);
    // L shape, the middle of its bounding box is outside it
    private static final PolygonBoundary L_SHAPE = new PolygonBoundary(List.of(
            p(0, 0), p(0, 2000), p(600, 2000),
            p(600, 600), p(2000, 600), p(2000, 0)
    ));

    @Test
    void plansShrinkInsideEachOther() {
        checkPlans(CIRCLE, 8, 50);
        checkPlans(SMALL_CIRCLE, 3, 1000); // final radius clamped to 40
        checkPlans(L_SHAPE, 2, 30);
        checkPlans(L_SHAPE, 4, 30);
        assertEquals(1000, StormPlan.create(CIRCLE, 8, 50, StormPace.NORMAL, 0, 0).zones().get(0).radiusMeters());
    }

    private void checkPlans(GameBoundary boundary, int phases, double finalRadius) {
        StormPace pace = StormPace.NORMAL;
        for (long seed = 0; seed < 200; seed++) {
            StormPlan plan = StormPlan.create(boundary, phases, finalRadius, pace, seed, 1000);
            List<Zone> zones = plan.zones();
            assertEquals(phases + 1, zones.size());
            double r0 = zones.get(0).radiusMeters();
            double last = Math.min(finalRadius, r0 / 2);
            assertTrue(boundary.containsCoordinates(zones.get(0).center()));
            if (boundary instanceof PolygonBoundary polygon) {
                for (GeoPoint corner : polygon.getPoints()) {
                    assertTrue(StormPlan.distanceMeters(zones.get(0).center(), corner) <= r0 + 1e-6);
                }
            }

            for (int k = 1; k <= phases; k++) {
                Zone prev = zones.get(k - 1);
                Zone zone = zones.get(k);
                assertEquals(r0 - (r0 - last) * k / phases, zone.radiusMeters(), 1e-6);
                double moved = StormPlan.distanceMeters(prev.center(), zone.center());
                assertTrue(moved + zone.radiusMeters() <= prev.radiusMeters() + 0.5);
                assertTrue(boundary.containsCoordinates(zone.center()));
            }
            assertEquals(last, zones.get(phases).radiusMeters(), 1e-6);

            StormPlan again = StormPlan.create(boundary, phases, finalRadius, pace, seed, 1000);
            for (int k = 0; k <= phases; k++) assertSameZone(zones.get(k), again.zones().get(k));

            assertSameZone(zones.get(0), plan.zoneAt(1000 + pace.graceMillis / 2));
            Zone half = plan.zoneAt(1000 + pace.graceMillis + pace.shrinkMillis / 2);
            assertEquals((zones.get(0).radiusMeters() + zones.get(1).radiusMeters()) / 2, half.radiusMeters(), 1e-6);
            assertEquals((zones.get(0).center().getLat() + zones.get(1).center().getLat()) / 2, half.center().getLat(), 1e-9);
            assertEquals((zones.get(0).center().getLng() + zones.get(1).center().getLng()) / 2, half.center().getLng(), 1e-9);
            assertSameZone(zones.get(phases), plan.zoneAt(1000 + 24 * 3600 * 1000L));
        }
    }

    private static void assertSameZone(Zone expected, Zone actual) {
        assertEquals(expected.center().getLat(), actual.center().getLat(), 1e-12);
        assertEquals(expected.center().getLng(), actual.center().getLng(), 1e-12);
        assertEquals(expected.radiusMeters(), actual.radiusMeters(), 1e-9);
    }

    @Test
    void isInStorm() {
        StormPlan plan = StormPlan.create(CIRCLE, 4, 50, StormPace.NORMAL, 7, 0);
        long end = 24 * 3600 * 1000L;
        Zone last = plan.zoneAt(end);
        double r = last.radiusMeters();
        GeoPoint c = last.center();
        // step towards the middle of the play area so we stay inside it
        double dir = c.getLat() > ORIGIN_LAT ? -1 : 1;
        GeoPoint edgePlus = new GeoPoint(c.getLat() + dir * (r + 20) / 111320, c.getLng());
        GeoPoint edgePlus80 = new GeoPoint(c.getLat() + dir * (r + 80) / 111320, c.getLng());

        assertTrue(plan.isInStorm(CIRCLE, p(1500, 0), 0, 0));
        assertFalse(plan.isInStorm(CIRCLE, p(900, 0), 0, 0));
        assertTrue(plan.isInStorm(CIRCLE, edgePlus, 0, end));
        assertTrue(plan.isInStorm(CIRCLE, edgePlus, 10, end));
        assertFalse(plan.isInStorm(CIRCLE, edgePlus, 30, end));
        // tolerance stops at 50 m
        assertTrue(plan.isInStorm(CIRCLE, edgePlus80, 500, end));
        assertFalse(plan.isInStorm(CIRCLE, c, 0, end));
    }
}
