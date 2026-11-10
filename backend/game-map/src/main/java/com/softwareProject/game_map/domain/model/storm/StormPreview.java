package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.BoundaryValidator;
import com.softwareProject.game_map.domain.model.GameBoundary;
import com.softwareProject.game_map.domain.model.GameSettings;

import java.util.Arrays;
import java.util.List;

// Lobby estimates for a play area: the allowed final radii and, per pace, how long the storm takes.
// finalRadiusMax may be below finalRadiusMin when the area is too narrow for a storm.
public record StormPreview(int finalRadiusMin, int finalRadiusMax, List<PaceEstimate> paces) {

    // Seconds from the start. The final zone is reached somewhere in [fastest, slowest], depending on where
    // the circles land (a shrink is stretched when its wall would outrun the pace's speed).
    public record PaceEstimate(StormPace pace, long firstShrinkSeconds,
                               long finalSizeFastestSeconds, long finalSizeSlowestSeconds) {}

    // A non-finite or non-positive final radius means the largest allowed.
    public static StormPreview of(GameBoundary boundary, int phases, double finalRadiusMeters) {
        if (boundary == null) {
            throw new IllegalArgumentException("Draw a play area first.");
        }
        String problem = BoundaryValidator.validate(boundary);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
        if (phases < 1 || phases > GameSettings.MAX_STORM_PHASES) {
            throw new IllegalArgumentException("The storm must shrink from 1 to " + GameSettings.MAX_STORM_PHASES + " times");
        }
        BoundaryGeometry geometry = BoundaryGeometry.of(boundary);
        double[] r = StormRadii.radii(geometry, phases, finalRadiusMeters);
        List<PaceEstimate> paces = Arrays.stream(StormPace.values()).map(pace -> estimate(pace, r)).toList();
        return new StormPreview((int) GameSettings.MIN_STORM_FINAL_RADIUS, StormRadii.largestFinalRadius(geometry), paces);
    }

    // Shrink k's wall travels drop + |centre shift|, where drop = r[k-1] - r[k]. Zone k nests inside zone k-1
    // (zone 1 inside the play area, so inside zone 0), so the shift is between 0 and drop.
    private static PaceEstimate estimate(StormPace pace, double[] r) {
        int phases = r.length - 1;
        long fastest = pace.graceMillis() + (phases - 1) * pace.holdMillis();
        long slowest = fastest;
        for (int k = 1; k <= phases; k++) {
            double drop = r[k - 1] - r[k];
            fastest += pace.shrinkMillis(drop);
            // + 1 ms: rounding can make the computed shift a hair longer than the drop
            slowest += Math.max(pace.shrinkMillis(drop), pace.travelMillis(2 * drop) + 1);
        }
        return new PaceEstimate(pace, pace.graceMillis() / 1000,
                Math.floorDiv(fastest, 1000), Math.ceilDiv(slowest, 1000));
    }
}
