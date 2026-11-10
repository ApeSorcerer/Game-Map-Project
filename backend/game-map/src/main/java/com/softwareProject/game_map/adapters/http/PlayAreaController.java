package com.softwareProject.game_map.adapters.http;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.PolygonBoundary;
import com.softwareProject.game_map.domain.model.playarea.StrokeShape;
import com.softwareProject.game_map.domain.model.playarea.StrokeShape.MapPoint;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

// The play-area editor asks here whether a shape will save, and what polygon a freehand stroke makes,
// so the server's rules are the only ones.
@RestController
@CrossOrigin
@RequestMapping("/play-area")
public class PlayAreaController {
    // A stroke sampled every 4 px is a few hundred points, and the editor thins longer ones to this. Shaping costs
    // about n² for a zig-zag, so the cap also keeps one request from taking seconds of CPU.
    static final int STROKE_POINTS_MAX = 1500;
    // Leaflet repeats the world sideways, so a stroke on a copy has longitudes past ±180°; a few copies out is plenty
    static final double STROKE_LNG_MAX = 1080;
    // what the editor shows when a stroke is too small to be a play area
    static final String STROKE_TOO_SMALL = "Draw a loop all the way around the play area.";

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record CheckResponse(String problem) {}

    public record StrokeRequest(List<BoundaryRequest.PointRequest> points) {}

    // A POLYGON in the GameBoundary JSON shape. Not a PolygonBoundary: its corners keep the stroke's longitudes,
    // which can be past ±180° on the map's world copies.
    public record StrokePolygon(String type, List<MapPoint> points) {
        StrokePolygon(List<MapPoint> points) {
            this("POLYGON", points);
        }
    }

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record StrokeResponse(StrokePolygon boundary, String problem) {}

    /** What's wrong with a play area, in words for the host, or null when it will save. */
    @PostMapping("/check")
    public CheckResponse check(@RequestBody BoundaryRequest boundary) {
        try {
            boundary.toDomain();
            return new CheckResponse(null);
        } catch (IllegalArgumentException problem) {
            return new CheckResponse(problem.getMessage());
        }
    }

    /**
     * The polygon for a freehand stroke and what's wrong with it, or no polygon and why when the stroke is
     * too small. The corners keep the stroke's longitudes; the problem is judged as the editor saves it,
     * moved back onto the main world copy.
     */
    @PostMapping("/from-stroke")
    public StrokeResponse fromStroke(@RequestBody StrokeRequest request) {
        List<MapPoint> corners = StrokeShape.polygonFromStroke(strokeOf(request));
        if (corners == null) return new StrokeResponse(null, STROKE_TOO_SMALL);
        return new StrokeResponse(new StrokePolygon(corners), problemOf(StrokeShape.onMainWorldCopy(corners)));
    }

    private static String problemOf(List<MapPoint> corners) {
        try {
            new PolygonBoundary(corners.stream().map(p -> new GeoPoint(p.lat(), p.lng())).toList());
            return null;
        } catch (IllegalArgumentException problem) {
            return problem.getMessage();
        }
    }

    private static List<MapPoint> strokeOf(StrokeRequest request) {
        if (request == null || request.points() == null) throw new IllegalArgumentException("A stroke needs its points.");
        List<BoundaryRequest.PointRequest> points = request.points();
        if (points.size() > STROKE_POINTS_MAX) {
            throw new IllegalArgumentException("A stroke can have at most " + STROKE_POINTS_MAX + " points.");
        }
        List<MapPoint> stroke = new ArrayList<>(points.size());
        for (int i = 0; i < points.size(); i++) {
            BoundaryRequest.PointRequest p = points.get(i);
            boolean valid = p != null && p.lat() != null && p.lng() != null
                    && Double.isFinite(p.lat()) && Double.isFinite(p.lng())
                    && Math.abs(p.lat()) <= 90 && Math.abs(p.lng()) <= STROKE_LNG_MAX;
            if (!valid) throw new IllegalArgumentException("Point " + i + " of the stroke isn't a valid location.");
            stroke.add(new MapPoint(p.lat(), p.lng()));
        }
        return stroke;
    }
}
