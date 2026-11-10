package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.GameBoundary;
import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.GeoPoint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.softwareProject.game_map.domain.model.storm.StormFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class StormPlanTest {
    static final int SEEDS = 300;
    static final int MOVES = 30;
    static final double EPS = 0.5; // metres

    record Case(String name, GameBoundary boundary, double finalRadius) {}

    static List<Case> cases() {
        return List.of(
                new Case("circle", circle(500), 75),
                new Case("square", square(), 75),
                new Case("triangle", triangle(), 60),
                new Case("L-shape", lShape(), 50),
                new Case("arrow", arrow(), 40),
                new Case("drawn blob", drawnBlob(), 75),
                // the largest final radius validation allows (0.9 x inscribed), so the zone has little room to move
                new Case("tight circle", circle(100), 90));
    }

    // every phase count 1..8 with every pace across the seeds
    static GameSettings settingsFor(Case c, long seed) {
        int phases = 1 + (int) (seed % 8);
        StormPace pace = StormPace.values()[(int) (seed / 8 % StormPace.values().length)];
        return settings(c.boundary(), phases, pace, c.finalRadius());
    }

    // every segment from the start through MOVES move segments, walking segmentAt
    static List<StormSegment> walk(StormPlan plan) {
        List<StormSegment> out = new ArrayList<>();
        StormSegment s = plan.segmentAt(START);
        int moves = 0;
        while (moves < MOVES) {
            out.add(s);
            if (s.kind() == SegmentKind.MOVE) moves++;
            s = plan.segmentAt(s.endsAt());
        }
        return out;
    }

    @Test
    void plansHoldTheirInvariants() {
        for (Case c : cases()) {
            for (long seed = 0; seed < SEEDS; seed++) {
                checkPlan(c, seed);
            }
        }
    }

    private void checkPlan(Case c, long seed) {
        String ctx = c.name() + " seed " + seed;
        GameSettings settings = settingsFor(c, seed);
        StormPlan plan = StormPlan.create(seed, settings, START);
        BoundaryGeometry g = BoundaryGeometry.of(c.boundary());
        int n = settings.getStormPhases();
        double speed = settings.getStormPace().speedMps();

        List<StormSegment> segs = walk(plan);
        assertEquals(START, segs.get(0).startsAt(), ctx);
        assertEquals(SegmentKind.GRACE, segs.get(0).kind(), ctx);
        assertEquals(0, segs.get(0).index(), ctx);

        int shrinks = 0;
        for (int i = 0; i < segs.size(); i++) {
            StormSegment s = segs.get(i);
            String sctx = ctx + " segment " + i + " " + s.kind();
            assertTrue(s.endsAt() > s.startsAt(), sctx);
            if (i > 0) {
                assertEquals(segs.get(i - 1).endsAt(), s.startsAt(), sctx);
                assertEquals(segs.get(i - 1).index() + 1, s.index(), sctx);
                assertEquals(segs.get(i - 1).to(), s.from(), sctx);
            }
            switch (s.kind()) {
                case GRACE, HOLD, MOVE_HOLD -> assertEquals(s.from(), s.to(), sctx);
                case SHRINK, MOVE -> assertEquals(s.to(), s.next(), sctx);
            }
            if (s.kind() == SegmentKind.SHRINK) {
                shrinks++;
                assertEquals(shrinks, s.phase(), sctx);
                Circle from = s.from(), to = s.to();
                assertTrue(g.clearance(to.center()) >= to.radiusMeters() - EPS, sctx + " circle leaves the boundary");
                double dc = g.distanceMeters(from.center(), to.center());
                assertTrue(dc + to.radiusMeters() <= from.radiusMeters() + EPS, sctx + " not nested");
                assertWallSpeed(Math.abs(from.radiusMeters() - to.radiusMeters()) + dc, s, speed, sctx);
                if (shrinks == n) {
                    assertEquals(c.finalRadius(), to.radiusMeters(), 1e-9, sctx);
                }
            }
            if (s.kind() == SegmentKind.MOVE) {
                assertEquals(n, s.phase(), sctx);
                assertEquals(c.finalRadius(), s.to().radiusMeters(), 1e-9, sctx);
                double dc = g.distanceMeters(s.from().center(), s.to().center());
                assertWallSpeed(dc, s, speed, sctx);
                int steps = Math.max(1, (int) Math.ceil(dc / 5));
                for (int k = 0; k <= steps; k++) {
                    long t = s.startsAt() + (s.endsAt() - s.startsAt()) * k / steps;
                    Circle z = s.zoneAt(t);
                    assertTrue(g.clearance(z.center()) >= z.radiusMeters() - EPS, sctx + " move path leaves boundary");
                }
            }
            // zone centre is safe once the zone is inside the boundary
            boolean zoneInside = s.kind() != SegmentKind.GRACE && !(s.kind() == SegmentKind.SHRINK && s.phase() == 1);
            long mid = (s.startsAt() + s.endsAt()) / 2;
            Circle zone = plan.zoneAt(mid);
            if (zoneInside) {
                assertFalse(plan.statusAt(zone.center(), 0, mid).inStorm(), sctx + " centre in storm");
            }
            // outside the zone (plus max tolerance) is storm, wherever that is
            GeoPoint outside = offset(g, zone.center(), zone.radiusMeters() + 60, seed + i);
            assertTrue(plan.statusAt(outside, 1000, mid).inStorm(), sctx + " outside not in storm");
        }
        assertEquals(n, shrinks, ctx);
        // far away from the play area
        assertTrue(plan.statusAt(at(5000, 5000), 10, START + 1).inStorm());
    }

    private static void assertWallSpeed(double travel, StormSegment s, double speed, String ctx) {
        double seconds = (s.endsAt() - s.startsAt()) / 1000.0;
        assertTrue(travel / seconds <= speed + 1e-6, ctx + " wall speed " + travel / seconds);
    }

    // point `distance` metres from p in a direction picked from k
    private static GeoPoint offset(BoundaryGeometry g, GeoPoint p, double distance, long k) {
        double a = (k * 2.399963) % (2 * Math.PI);
        return g.toGeo(g.x(p) + distance * Math.cos(a), g.y(p) + distance * Math.sin(a));
    }

    @Test
    void sameSeedSamePlan() {
        for (Case c : cases()) {
            for (long seed = 0; seed < 50; seed++) {
                GameSettings settings = settingsFor(c, seed);
                List<StormSegment> a = walk(StormPlan.create(seed, settings, START));
                // generate lazily in a different order: far future first
                StormPlan lazy = StormPlan.create(seed, settings, START);
                lazy.segmentAt(a.get(a.size() - 1).endsAt() + 3_600_000);
                assertEquals(a, walk(lazy), c.name() + " seed " + seed);
            }
            GameSettings settings = settingsFor(c, 1);
            assertNotEquals(walk(StormPlan.create(1, settings, START)), walk(StormPlan.create(2, settings, START)));
        }
    }
}
