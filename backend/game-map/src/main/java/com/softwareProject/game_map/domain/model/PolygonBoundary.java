package com.softwareProject.game_map.domain.model;

import java.util.List;

//TODO: Edge cases: null points,
//                  fewer than 3 points,
//                  a player exactly on edge.

public class PolygonBoundary implements GameBoundary {
    private List<GeoPoint> points;

    public PolygonBoundary() {}

    // Ray casting: draw a line from the point out to the east and count,
    // how many edges it crosses. odd = inside, even = outside.
    @Override public boolean containsCoordinates(GeoPoint point) {
        boolean inside = false;
        for (int i = 0, j = points.size() - 1; i < points.size(); j = i++) {
            GeoPoint a = points.get(i);
            GeoPoint b = points.get(j);
            //First part checks if points (a, b) are both north or both south, if both are true
            // the point (player), could not cross the edge (a, b) laterally.
            // Second part finds longitude where it crosses, then checks its to the right
            // of the player.
            boolean crosses = (a.getLat() > point.getLat()) != (b.getLat() > point.getLat())
                              && point.getLng() < (b.getLng() - a.getLng()) * (point.getLat() - a.getLat())
                              / (b.getLat() - a.getLat()) + a.getLng();
            // Each cross flips boolean.
            if (crosses) {
                inside = !inside;
            }
        }
        return inside;
    }

    public List<GeoPoint> getPoints() {
        return points;
    }

    public void setPoints(List<GeoPoint> points) {
        this.points = points;
    }
}
