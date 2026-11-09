package com.softwareProject.game_map.model.storm;

import com.softwareProject.game_map.model.GameBoundary;
import com.softwareProject.game_map.model.GameSettings;
import com.softwareProject.game_map.model.GeoPoint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.softwareProject.game_map.model.storm.BoundaryGeometryTest.*;
import static org.junit.jupiter.api.Assertions.*;

class StormPlanTest {
    static final long START = 1_730_000_000_000L;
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

    // what a freehand drawing gives: 30 corners on a wavy, star-like outline about 1.5 km across, concave
    static GameBoundary drawnBlob() {
        double[] xy = new double[60];
        for (int i = 0; i < 30; i++) {
            double a = 2 * Math.PI * i / 30;
            double r = 600 + 250 * Math.sin(5 * a) + 80 * Math.sin(13 * a);
            xy[2 * i] = r * Math.cos(a);
            xy[2 * i + 1] = r * Math.sin(a);
        }
        return polygon(xy);
    }

    static GameSettings settings(GameBoundary boundary, int phases, int grace, double speed, double finalRadius) {
        GameSettings s = new GameSettings();
        s.setBoundary(boundary);
        s.setStormEnabled(true);
        s.setStormPhases(phases);
        s.setStormGraceSeconds(grace);
        s.setStormHoldSeconds(30);
        s.setStormShrinkSeconds(20);
        s.setStormMovePauseSeconds(15);
        s.setStormSpeedMps(speed);
        s.setStormFinalRadiusMeters(finalRadius);
        return s;
    }

    static GameSettings settingsFor(Case c, long seed) {
        int phases = 1 + (int) (seed % 8);
        int grace = seed % 5 == 0 ? 0 : 60;
        double speed = seed % 3 == 0 ? 20 : 1.0;
        return settings(c.boundary(), phases, grace, speed, c.finalRadius());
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
    void finalZoneStillMovesWhenItNearlyFillsThePlayArea() {
        for (long seed = 0; seed < SEEDS; seed++) {
            StormPlan plan = StormPlan.create(seed, settings(circle(100), 1, 0, 1.0, 90), START);
            List<StormSegment> moves = walk(plan).stream().filter(s -> s.kind() == SegmentKind.MOVE).toList();
            long moved = moves.stream()
                    .filter(s -> plan.geometry().distanceMeters(s.from().center(), s.to().center()) > 1)
                    .count();
            assertTrue(moved >= moves.size() * 0.9, "seed " + seed + ": only " + moved + " of " + moves.size() + " moves went anywhere");
        }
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
        double speed = settings.getStormSpeedMps();
        assertEquals(n, plan.totalPhases(), ctx);

        List<StormSegment> segs = walk(plan);
        assertEquals(START, segs.get(0).startsAt(), ctx);
        assertEquals(settings.getStormGraceSeconds() > 0 ? SegmentKind.GRACE : SegmentKind.SHRINK, segs.get(0).kind(), ctx);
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
            assertEquals(s.kind() == SegmentKind.MOVE_HOLD || s.kind() == SegmentKind.MOVE, s.moving(), sctx);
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
                assertFalse(plan.isInStorm(zone.center(), 0, mid), sctx + " centre in storm");
            }
            // outside the zone (plus max tolerance) is storm, wherever that is
            GeoPoint outside = offset(g, zone.center(), zone.radiusMeters() + 60, seed + i);
            assertTrue(plan.isInStorm(outside, 1000, mid), sctx + " outside not in storm");
        }
        assertEquals(n, shrinks, ctx);
        // far away from the play area
        assertTrue(plan.isInStorm(at(5000, 5000), 10, START + 1));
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

    @Test
    void segmentAtBoundaries() {
        StormPlan plan = StormPlan.create(7, settings(square(), 3, 60, 1.0, 75), START);
        StormSegment first = plan.segmentAt(START);
        assertEquals(SegmentKind.GRACE, first.kind());
        assertSame(first, plan.segmentAt(START - 100_000));
        assertEquals(START + 60_000, first.endsAt());
        assertEquals(first, plan.segmentAt(first.endsAt() - 1));
        StormSegment second = plan.segmentAt(first.endsAt());
        assertEquals(SegmentKind.SHRINK, second.kind());
        assertEquals(1, second.phase());
        assertEquals(first.next(), second.to());
        // zone interpolates over the shrink
        assertEquals(second.from(), plan.zoneAt(second.startsAt()));
        double mid = plan.zoneAt((second.startsAt() + second.endsAt()) / 2).radiusMeters();
        assertEquals((second.from().radiusMeters() + second.to().radiusMeters()) / 2, mid, 1e-3);
        // a day later we are still moving
        StormSegment late = plan.segmentAt(START + 86_400_000L);
        assertTrue(late.moving());
        assertEquals(3, late.phase());
    }

    @Test
    void stormToleranceOnCircle() {
        StormPlan plan = StormPlan.create(3, settings(circle(500), 4, 300, 1.0, 75), START);
        long t = START + 1000; // GRACE: zone is the whole circle
        GeoPoint p520 = at(520, 0);
        assertTrue(plan.isInStorm(p520, 0, t));
        assertFalse(plan.isInStorm(p520, 30, t));
        assertFalse(plan.isInStorm(p520, 100, t));
        assertTrue(plan.isInStorm(p520, Double.NaN, t));
        assertTrue(plan.isInStorm(p520, -40, t));
        assertTrue(plan.isInStorm(at(560, 0), 100, t)); // tolerance capped at 50
        assertFalse(plan.isInStorm(at(0, 0), 0, t));
    }

    @Test
    void oversizedFinalRadiusIsClamped() {
        for (int phases : new int[]{1, 4}) {
            StormPlan plan = StormPlan.create(5, settings(circle(500), phases, 0, 1.0, 10_000), START);
            StormSegment last = plan.segmentAt(START);
            while (!last.moving()) {
                last = plan.segmentAt(last.endsAt());
            }
            assertEquals(450, last.from().radiusMeters(), 1e-9);
        }
    }

    @Test
    void rejectsDisabledStorm() {
        GameSettings s = settings(square(), 3, 60, 1.0, 75);
        s.setStormEnabled(false);
        assertThrows(IllegalArgumentException.class, () -> StormPlan.create(1, s, START));
        GameSettings noBoundary = settings(null, 3, 60, 1.0, 75);
        assertThrows(IllegalArgumentException.class, () -> StormPlan.create(1, noBoundary, START));
        assertThrows(IllegalArgumentException.class, () -> StormPlan.create(1, null, START));
    }
}
