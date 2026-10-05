package com.softwareProject.game_map.model;

import java.util.List;

public class PolygonBoundary implements GameBoundary {
    private List<GeoPoint> points;

    public PolygonBoundary() {}

    @Override public boolean containsCoordinates(GeoPoint point) {
        //draw a line from the point out to the east and count,
        // how many edges it crosses. odd = inside, even = outside.
        boolean inside = false;
        for (int i = 0, j = points.size() - 1; i < points.size(); j = i++) {
            GeoPoint a = points.get(i);
            GeoPoint b = points.get(j);
            boolean crosses = (a.getLat() > point.getLat()) != (b.getLat() > point.getLat())
                              && point.getLng() < (b.getLng() - a.getLng()) * (point.getLat() - a.getLat())
                              / (b.getLat() - a.getLat()) + a.getLng();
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
