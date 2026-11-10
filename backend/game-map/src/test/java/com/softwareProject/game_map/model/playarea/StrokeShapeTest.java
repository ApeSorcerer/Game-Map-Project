package com.softwareProject.game_map.model.playarea;

import com.softwareProject.game_map.model.BoundaryValidator;
import com.softwareProject.game_map.model.GeoPoint;
import com.softwareProject.game_map.model.PolygonBoundary;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static com.softwareProject.game_map.model.playarea.StrokeFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

// Property checks that validated the editor's TypeScript version, on fixed seeds.
class StrokeShapeTest {

    private static PolygonBoundary shapeOf(List<double[]> stroke, String what) {
        PolygonBoundary polygon = StrokeShape.polygonFromStroke(geo(stroke));
        assertNotNull(polygon, what + ": no shape");
        assertNull(BoundaryValidator.validate(polygon), what + ": " + BoundaryValidator.validate(polygon));
        assertTrue(polygon.getPoints().size() <= 30, what + ": " + polygon.getPoints().size() + " corners");
        return polygon;
    }

    @Test
    void wobblyLoopsOfEverySizeComeOutValid() {
        SplittableRandom random = new SplittableRandom(20261110);
        int graspable = 0;
        for (int i = 0; i < 300; i++) {
            double radius = 50 * Math.pow(30, random.nextDouble()); // 100 m to 3 km across
            Loop loop = new Loop(random, radius);
            double overshoot = Math.toRadians(random.nextDouble(-5, 80));
            double drift = overshoot > 0 ? random.nextDouble(-0.08, 0.08) : 0;
            List<double[]> stroke = loop.trace(random.nextDouble(0, 2 * Math.PI), overshoot, drift,
                    random.nextBoolean(), random.nextDouble(150, 400));
            PolygonBoundary polygon = shapeOf(stroke, "loop " + i);
            if (polygon.getPoints().size() <= StrokeShape.DRAWN_POINTS_TARGET) graspable++;
        }
        // a smooth loop needs few corners: nearly all fit the target, not just the hard limit
        assertTrue(graspable >= 285, graspable + " of 300 loops within " + StrokeShape.DRAWN_POINTS_TARGET + " corners");
    }

    @Test
    void narrowBowedStripsKeepTheirArea() {
        SplittableRandom random = new SplittableRandom(7);
        for (int i = 0; i < 200; i++) {
            double length = random.nextDouble(300, 1500);
            double width = random.nextDouble(30, 80);
            double bow = random.nextDouble(0, 0.3) * length;
            List<double[]> outline = bowedStrip(length, width, bow, random.nextDouble(0, 2 * Math.PI));
            double step = (length + 2 * bow) / random.nextDouble(200, 400) * STEP_PX;
            List<double[]> stroke = trace(outline, step, random.nextDouble(), random.nextDouble(0, 0.03),
                    random.nextDouble(0, 0.04) * width, 0, random);
            PolygonBoundary polygon = shapeOf(stroke, "strip " + i);
            double kept = area(local(polygon)) / area(firstLap(stroke));
            assertTrue(kept >= 0.95, "strip " + i + " (" + Math.round(length) + " x " + Math.round(width)
                    + " m) kept " + Math.round(kept * 100) + "% of its area");
        }
    }

    @Test
    void roundLoopCarriedPastItsStartIsTrimmed() {
        SplittableRandom random = new SplittableRandom(42);
        for (int i = 0; i < 120; i++) {
            double radius = random.nextDouble(100, 1500);
            Loop loop = new Loop(random, radius);
            double start = random.nextDouble(0, 2 * Math.PI);
            double overshoot = Math.toRadians(random.nextDouble(10, 60));
            // the hand drifts out, in or not at all while carrying on past the start
            double drift = switch (i % 3) {
                case 0 -> random.nextDouble(0.08, 0.15);
                case 1 -> -random.nextDouble(0.08, 0.15);
                default -> 0;
            };
            boolean clockwise = random.nextBoolean();
            List<double[]> stroke = loop.trace(start, overshoot, drift, clockwise, random.nextDouble(150, 400));
            PolygonBoundary polygon = shapeOf(stroke, "overshoot " + i);
            // every corner sits on the loop as drawn the first time round: the run-on left no spike or hook
            List<double[]> lap = loop.lap(start);
            for (double[] corner : local(polygon)) {
                double off = distanceToRing(corner, lap);
                assertTrue(off <= 0.02 * radius, "overshoot " + i + ": a corner " + Math.round(off)
                        + " m off the loop (radius " + Math.round(radius) + " m, drift " + drift + ")");
            }
        }
    }

    @Test
    void cornerOrTipCarriedOnPastLeavesNoSpike() {
        SplittableRandom random = new SplittableRandom(99);
        for (int i = 0; i < 80; i++) {
            double side = random.nextDouble(100, 2000);
            // a square from one corner, or a triangle from its tip, carried on straight past it
            List<double[]> outline = i % 2 == 0
                    ? List.of(new double[] {0, 0}, new double[] {side, 0}, new double[] {side, side}, new double[] {0, side})
                    : List.of(new double[] {0, 0}, new double[] {side, 0}, new double[] {side / 2, side * Math.sqrt(3) / 2});
            outline = rotate(outline, random.nextDouble(0, 2 * Math.PI));
            double step = side / random.nextDouble(150, 300) * STEP_PX;
            double runOn = random.nextDouble(0.08, 0.2) * side;
            List<double[]> stroke = trace(outline, step, 0, 0, random.nextDouble(0, 0.004) * side, runOn, random);
            PolygonBoundary polygon = shapeOf(stroke, "corner " + i);
            for (double[] corner : local(polygon)) {
                double outside = inside(corner, outline) ? 0 : distanceToRing(corner, outline);
                assertTrue(outside <= 0.01 * side + 1, "corner " + i + ": a spike " + Math.round(outside)
                        + " m outside (side " + Math.round(side) + " m, run-on " + Math.round(runOn) + " m)");
            }
        }
    }

    @Test
    void twoLobesJoinedByANarrowNeckAreBothKept() {
        // two 200 m squares joined by a neck 100 m long and 30 m wide
        List<double[]> outline = List.of(
                new double[] {0, 0}, new double[] {200, 0}, new double[] {200, 85}, new double[] {300, 85},
                new double[] {300, 0}, new double[] {500, 0}, new double[] {500, 200}, new double[] {300, 200},
                new double[] {300, 115}, new double[] {200, 115}, new double[] {200, 200}, new double[] {0, 200});
        double drawn = area(outline);
        SplittableRandom random = new SplittableRandom(3);
        for (int i = 0; i < 16; i++) {
            double step = 500 / random.nextDouble(200, 400) * STEP_PX;
            List<double[]> stroke = trace(outline, step, i / 16.0, random.nextDouble(0, 0.04), random.nextDouble(0, 2), 0, random);
            PolygonBoundary polygon = shapeOf(stroke, "neck " + i);
            double kept = area(local(polygon)) / drawn;
            assertTrue(kept >= 0.95, "neck " + i + " kept " + Math.round(kept * 100) + "% of its area");
        }
    }

    @Test
    void tapsAndFlicksAreNoShape() {
        assertNull(StrokeShape.polygonFromStroke(List.of()));
        assertNull(StrokeShape.polygonFromStroke(List.of(at(0, 0), at(30, 0))));
        // a 12 m scribble: under the 20 m minimum, however many points
        List<GeoPoint> flick = new ArrayList<>();
        for (int i = 0; i < 40; i++) flick.add(at(6 * Math.cos(i * 0.3), 6 * Math.sin(i * 0.3)));
        assertNull(StrokeShape.polygonFromStroke(flick));
        // a straight line has no area: whatever comes out is not a play area
        List<GeoPoint> line = new ArrayList<>();
        for (int i = 0; i < 50; i++) line.add(at(i * 4, 0));
        PolygonBoundary flat = StrokeShape.polygonFromStroke(line);
        assertTrue(flat == null || BoundaryValidator.validate(flat) != null || area(local(flat)) < 1);
    }

    @Test
    void strokeOnASidewaysWorldCopyKeepsItsLongitudes() {
        Loop loop = new Loop(new SplittableRandom(5), 300);
        List<GeoPoint> stroke = new ArrayList<>();
        for (GeoPoint p : geo(loop.trace(0, 0.2, 0, false, 300))) stroke.add(new GeoPoint(p.getLat(), p.getLng() + 360));
        PolygonBoundary polygon = StrokeShape.polygonFromStroke(stroke);
        assertNotNull(polygon);
        assertTrue(polygon.getPoints().stream().allMatch(p -> p.getLng() > 300), "corners stay on the copy drawn on");
        PolygonBoundary wrapped = StrokeShape.onMainWorldCopy(polygon);
        assertNull(BoundaryValidator.validate(wrapped));
        for (int i = 0; i < polygon.getPoints().size(); i++) {
            assertEquals(polygon.getPoints().get(i).getLng() - 360, wrapped.getPoints().get(i).getLng(), 1e-9);
        }
    }
}
