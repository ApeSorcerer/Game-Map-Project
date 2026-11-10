package com.softwareProject.game_map.adapters.http;

import com.softwareProject.game_map.domain.model.CircleBoundary;
import com.softwareProject.game_map.domain.model.GameBoundary;
import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.PolygonBoundary;

import java.util.ArrayList;
import java.util.List;

/**
 * A play area as the editor sends it ({"type": "CIRCLE" | "POLYGON", ...}, the GameBoundary JSON shape), read
 * without the domain's checks so that a shape the domain rejects becomes an answer in words rather than an
 * unreadable request. Only a type other than CIRCLE or POLYGON makes the request unreadable.
 */
public record BoundaryRequest(String type, PointRequest center, Double radiusMeters, List<PointRequest> points) {

    public record PointRequest(Double lat, Double lng) {}

    public BoundaryRequest {
        if (!"CIRCLE".equals(type) && !"POLYGON".equals(type)) {
            throw new IllegalArgumentException("A play area is a CIRCLE or a POLYGON");
        }
    }

    /** The domain boundary; an IllegalArgumentException says, for the host, what's wrong with it. */
    public GameBoundary toDomain() {
        if ("CIRCLE".equals(type)) {
            return new CircleBoundary(geoPoint(center), radiusMeters == null ? Double.NaN : radiusMeters);
        }
        List<GeoPoint> corners = new ArrayList<>();
        if (points != null) for (PointRequest point : points) corners.add(geoPoint(point));
        return new PolygonBoundary(corners);
    }

    // a missing coordinate makes a missing point, which the domain reports as such
    private static GeoPoint geoPoint(PointRequest point) {
        if (point == null || point.lat() == null || point.lng() == null) return null;
        return new GeoPoint(point.lat(), point.lng());
    }
}
