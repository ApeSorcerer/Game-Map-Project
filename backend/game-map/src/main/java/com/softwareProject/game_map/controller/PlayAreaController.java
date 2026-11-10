package com.softwareProject.game_map.controller;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.softwareProject.game_map.model.BoundaryValidator;
import com.softwareProject.game_map.model.GameBoundary;
import com.softwareProject.game_map.model.GeoPoint;
import com.softwareProject.game_map.model.PolygonBoundary;
import com.softwareProject.game_map.model.playarea.StrokeShape;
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
    // a stroke sampled every 4 px is a few hundred points; this is far more than a hand draws
    static final int STROKE_POINTS_MAX = 5000;
    // Leaflet repeats the world sideways, so a stroke on a copy has longitudes past ±180°; a few copies out is plenty
    static final double STROKE_LNG_MAX = 1080;
    // what the editor shows when a stroke is too small to be a play area
    static final String STROKE_TOO_SMALL = "Draw a loop all the way around the play area.";

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record CheckResponse(String problem) {}

    public record StrokePoint(Double lat, Double lng) {}

    public record StrokeRequest(List<StrokePoint> points) {}

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record StrokeResponse(GameBoundary boundary, String problem) {}

    /** What's wrong with a play area, in words for the host, or null when it will save. */
    @PostMapping("/check")
    public CheckResponse check(@RequestBody GameBoundary boundary) {
        return new CheckResponse(BoundaryValidator.validate(boundary));
    }

    /**
     * The polygon for a freehand stroke and what's wrong with it, or no polygon and why when the stroke is
     * too small. The corners keep the stroke's longitudes; the problem is judged as the editor saves it,
     * moved back onto the main world copy.
     */
    @PostMapping("/from-stroke")
    public StrokeResponse fromStroke(@RequestBody StrokeRequest request) {
        List<GeoPoint> stroke = strokeOf(request);
        PolygonBoundary polygon = StrokeShape.polygonFromStroke(stroke);
        if (polygon == null) return new StrokeResponse(null, STROKE_TOO_SMALL);
        return new StrokeResponse(polygon, BoundaryValidator.validate(StrokeShape.onMainWorldCopy(polygon)));
    }

    private static List<GeoPoint> strokeOf(StrokeRequest request) {
        if (request == null || request.points() == null) throw new IllegalArgumentException("A stroke needs its points.");
        List<StrokePoint> points = request.points();
        if (points.size() > STROKE_POINTS_MAX) {
            throw new IllegalArgumentException("A stroke can have at most " + STROKE_POINTS_MAX + " points.");
        }
        List<GeoPoint> stroke = new ArrayList<>(points.size());
        for (int i = 0; i < points.size(); i++) {
            StrokePoint p = points.get(i);
            boolean valid = p != null && p.lat() != null && p.lng() != null
                    && Double.isFinite(p.lat()) && Double.isFinite(p.lng())
                    && Math.abs(p.lat()) <= 90 && Math.abs(p.lng()) <= STROKE_LNG_MAX;
            if (!valid) throw new IllegalArgumentException("Point " + i + " of the stroke isn't a valid location.");
            stroke.add(new GeoPoint(p.lat(), p.lng()));
        }
        return stroke;
    }
}
