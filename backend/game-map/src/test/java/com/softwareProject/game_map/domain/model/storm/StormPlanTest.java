package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.CircleBoundary;
import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.LocationVisibility;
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

    @Test
    void plansShrinkInsideEachOther() {
        checkPlans(CIRCLE, 8, 50);
        checkPlans(SMALL_CIRCLE, 3, 1000); // final radius clamped to 50
        checkPlans(CIRCLE, 2, 600); // final radius clamped to half the play area
        assertEquals(1000, StormPlan.create(CIRCLE, 8, 50, StormPace.NORMAL, 0, 0).zones().get(0).radiusMeters());
    }

    private void checkPlans(CircleBoundary boundary, int phases, double finalRadius) {
        StormPace pace = StormPace.NORMAL;
        for (long seed = 0; seed < 200; seed++) {
            StormPlan plan = StormPlan.create(boundary, phases, finalRadius, pace, seed, 1000);
            List<Zone> zones = plan.zones();
            assertEquals(phases + 1, zones.size());
            double r0 = zones.get(0).radiusMeters();
            double last = Math.max(50, Math.min(finalRadius, r0 / 2));
            assertSameZone(new Zone(boundary.getCenter(), boundary.getRadiusMeters()), zones.get(0));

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
        double dir = c.getLat() > ORIGIN_LAT ? -1 : 1;
        GeoPoint edgePlus = new GeoPoint(c.getLat() + dir * (r + 20) / 111320, c.getLng());
        GeoPoint edgePlus80 = new GeoPoint(c.getLat() + dir * (r + 80) / 111320, c.getLng());

        assertTrue(plan.isInStorm(p(1500, 0), 0, 0));
        assertFalse(plan.isInStorm(p(900, 0), 0, 0));
        assertTrue(plan.isInStorm(edgePlus, 0, end));
        assertTrue(plan.isInStorm(edgePlus, 10, end));
        assertFalse(plan.isInStorm(edgePlus, 30, end));
        // tolerance stops at 50 m
        assertTrue(plan.isInStorm(edgePlus80, 500, end));
        assertFalse(plan.isInStorm(c, 0, end));
    }

    @Test
    void stormNeedsACirclePlayArea() {
        GameSettings settings = new GameSettings();
        settings.setLocationVisibility(LocationVisibility.EXACT);
        settings.setStormEnabled(true);
        settings.setBoundary(new PolygonBoundary(List.of(p(0, 0), p(0, 500), p(500, 500), p(500, 0))));
        assertThrows(IllegalArgumentException.class, settings::validate);
        settings.setBoundary(CIRCLE);
        settings.validate();
    }
}
