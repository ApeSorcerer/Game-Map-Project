package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.GameBoundary;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static com.softwareProject.game_map.domain.model.storm.StormFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class StormStatusTest {
    // On real plans, at random times and places: the way back ends on safe ground (inside both the play
    // area and the zone), no safe point is nearer, and a safe status carries no way.
    @Test
    void wayLeadsToTheNearestSafePoint() {
        GameBoundary[] areas = {circle(500), square(), lShape(), arrow(), drawnBlob()};
        SplittableRandom random = new SplittableRandom(3);
        double[] accuracies = {0, 10, 40, 200, Double.NaN};
        int checked = 0;
        for (GameBoundary area : areas) {
            BoundaryGeometry g = BoundaryGeometry.of(area);
            for (long seed = 0; seed < 6; seed++) {
                StormPlan plan = StormPlan.create(seed, settings(area, 3, StormPace.TEST, 40), START);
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
