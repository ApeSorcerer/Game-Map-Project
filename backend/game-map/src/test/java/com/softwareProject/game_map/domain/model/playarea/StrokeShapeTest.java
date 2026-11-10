package com.softwareProject.game_map.domain.model.playarea;

import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.PolygonBoundary;
import com.softwareProject.game_map.domain.model.playarea.StrokeShape.MapPoint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

class StrokeShapeTest {
    static final double LAT0 = 53.2745;
    static final double LNG0 = -9.049;
    // the editor sends one point per 4 screen pixels
    static final double STEP_PX = 4;

    // Hand-drawn loops of every size, closed short of the start or carried past it, must all come out as a
    // polygon the play area accepts, and nearly all with few enough corners to drag comfortably.
    @Test
    void wobblyLoopsOfEverySizeComeOutValid() {
        SplittableRandom random = new SplittableRandom(20261110);
        int graspable = 0;
        for (int i = 0; i < 300; i++) {
            double radius = 50 * Math.pow(30, random.nextDouble()); // 100 m to 3 km across
            Loop loop = new Loop(random, radius);
            double overshoot = Math.toRadians(random.nextDouble(-5, 80));
            double drift = overshoot > 0 ? random.nextDouble(-0.08, 0.08) : 0;
            List<MapPoint> stroke = loop.trace(random.nextDouble(0, 2 * Math.PI), overshoot, drift,
                    random.nextBoolean(), random.nextDouble(150, 400));
            List<MapPoint> polygon = StrokeShape.polygonFromStroke(stroke);
            assertNotNull(polygon, "loop " + i + ": no shape");
            assertNull(problemOf(polygon), "loop " + i + ": " + problemOf(polygon));
            assertTrue(polygon.size() <= 30, "loop " + i + ": " + polygon.size() + " corners");
            if (polygon.size() <= StrokeShape.DRAWN_POINTS_TARGET) graspable++;
        }
        assertTrue(graspable >= 285, graspable + " of 300 loops within " + StrokeShape.DRAWN_POINTS_TARGET + " corners");
    }

    // what the domain says is wrong with these corners as a play area, or null when they make a valid one
    private static String problemOf(List<MapPoint> corners) {
        try {
            new PolygonBoundary(corners.stream().map(p -> new GeoPoint(p.lat(), p.lng())).toList());
            return null;
        } catch (IllegalArgumentException problem) {
            return problem.getMessage();
        }
    }

    // the point x metres east and y metres north of the origin
    private static MapPoint at(double x, double y) {
        return new MapPoint(LAT0 + y / StrokeShape.METERS_PER_DEGREE_LAT,
                LNG0 + x / (StrokeShape.METERS_PER_DEGREE_LAT * Math.cos(LAT0 * Math.PI / 180)));
    }

    /** A wobbly round loop, as a polar curve so one lap never crosses itself. */
    private static final class Loop {
        final double radius;
        final double[] amp = new double[4];   // shape harmonics 2..5
        final double[] phase = new double[4];
        final double[] jitterAmp = new double[3]; // the hand's small wobble, harmonics 9, 13, 17
        final double[] jitterPhase = new double[3];

        Loop(SplittableRandom random, double radius) {
            this.radius = radius;
            for (int k = 0; k < 4; k++) {
                amp[k] = random.nextDouble(0, 0.12) / (k + 1);
                phase[k] = random.nextDouble(0, 2 * Math.PI);
            }
            for (int k = 0; k < 3; k++) {
                jitterAmp[k] = random.nextDouble(0, 0.006);
                jitterPhase[k] = random.nextDouble(0, 2 * Math.PI);
            }
        }

        // the drawn radius at angle theta (radians), before any drift
        double r(double theta) {
            double f = 1;
            for (int k = 0; k < 4; k++) f += amp[k] * Math.cos((k + 2) * theta + phase[k]);
            int[] freq = {9, 13, 17};
            for (int k = 0; k < 3; k++) f += jitterAmp[k] * Math.cos(freq[k] * theta + jitterPhase[k]);
            return radius * f;
        }

        /**
         * The loop traced from `start` (radians) for a full turn plus `overshoot` (radians, negative to stop
         * short), with the radius drifting by `drift` (a share of the radius) over the overshoot only, sampled
         * as on a screen where the loop is `screenPx` across.
         */
        List<MapPoint> trace(double start, double overshoot, double drift, boolean clockwise, double screenPx) {
            double step = 2 * radius / screenPx * STEP_PX; // metres between samples
            double sweep = 2 * Math.PI + overshoot;
            List<MapPoint> points = new ArrayList<>();
            double t = 0;
            while (t <= sweep) {
                double theta = start + (clockwise ? -t : t);
                double extra = t > 2 * Math.PI ? drift * (t - 2 * Math.PI) / overshoot : 0;
                double rr = r(theta) + radius * extra;
                points.add(at(rr * Math.cos(theta), rr * Math.sin(theta)));
                t += step / Math.max(rr, 1);
            }
            return points;
        }
    }
}
