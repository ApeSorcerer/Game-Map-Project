package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.CircleBoundary;
import com.softwareProject.game_map.domain.model.GameBoundary;
import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.PolygonBoundary;

import java.util.ArrayList;
import java.util.List;

// Play areas and settings for the storm tests, in metres around a fixed origin.
final class StormFixtures {
    static final long START = 1_730_000_000_000L;
    static final double LAT0 = 52.09;
    static final double LNG0 = 5.12;

    private StormFixtures() {}

    // point at (x east, y north) metres from the origin
    static GeoPoint at(double x, double y) {
        return new GeoPoint(LAT0 + y / LocalProjection.METRES_PER_DEGREE,
                LNG0 + x / (Math.cos(Math.toRadians(LAT0)) * LocalProjection.METRES_PER_DEGREE));
    }

    static CircleBoundary circle(double radius) {
        return new CircleBoundary(at(0, 0), radius);
    }

    static PolygonBoundary polygon(double... xy) {
        List<GeoPoint> pts = new ArrayList<>();
        for (int i = 0; i < xy.length; i += 2) {
            pts.add(at(xy[i], xy[i + 1]));
        }
        return new PolygonBoundary(pts);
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

    static GameSettings settings(GameBoundary boundary, int phases, StormPace pace, double finalRadius) {
        GameSettings s = new GameSettings();
        s.setBoundary(boundary);
        s.setStormEnabled(true);
        s.setStormPhases(phases);
        s.setStormPace(pace);
        s.setStormFinalRadiusMeters(finalRadius);
        return s;
    }
}
