package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.GameBoundary;
import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.LocationVisibility;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.softwareProject.game_map.domain.model.storm.StormFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class StormPreviewTest {

    record Shape(String name, GameBoundary boundary, double finalRadius) {}

    static final List<Shape> SHAPES = List.of(
            new Shape("circle", circle(500), 75),
            new Shape("square", square(), 75),
            new Shape("L-shape", lShape(), 50),
            new Shape("drawn blob", drawnBlob(), 75),
            // asks for more than fits, so the preview must clamp like the plan does
            new Shape("oversized final", circle(300), 10_000));

    // The estimate is only useful if real games land inside it: for every shape, pace and phase count,
    // the time from the start to the end of the last shrink lies within [fastest, slowest].
    @Test
    void realPlansFinishShrinkingWithinTheEstimate() {
        for (Shape shape : SHAPES) {
            for (int phases = 1; phases <= GameSettings.MAX_STORM_PHASES; phases++) {
                StormPreview preview = StormPreview.of(shape.boundary(), phases, shape.finalRadius());
                for (StormPreview.PaceEstimate estimate : preview.paces()) {
                    for (long seed = 0; seed < 40; seed++) {
                        String ctx = shape.name() + " " + phases + " phases " + estimate.pace() + " seed " + seed;
                        StormPlan plan = StormPlan.create(seed, settings(shape.boundary(), phases, estimate.pace(), shape.finalRadius()), START);
                        long elapsed = lastShrinkEnd(plan, phases) - START;
                        assertTrue(elapsed >= estimate.finalSizeFastestSeconds() * 1000,
                                ctx + ": " + elapsed + " ms < fastest " + estimate.finalSizeFastestSeconds() + " s");
                        assertTrue(elapsed <= estimate.finalSizeSlowestSeconds() * 1000,
                                ctx + ": " + elapsed + " ms > slowest " + estimate.finalSizeSlowestSeconds() + " s");
                        assertEquals(plan.segmentAt(START).endsAt() - START, estimate.firstShrinkSeconds() * 1000, ctx);
                    }
                }
            }
        }
    }

    private static long lastShrinkEnd(StormPlan plan, int phases) {
        StormSegment s = plan.segmentAt(START);
        while (!(s.kind() == SegmentKind.SHRINK && s.phase() == phases)) {
            s = plan.segmentAt(s.endsAt());
        }
        return s.endsAt();
    }

    // The preview's largest final radius is exactly the line settings validation draws.
    @Test
    void finalRadiusMaxIsWhatValidationAllows() {
        for (Shape shape : SHAPES) {
            int max = StormPreview.of(shape.boundary(), 4, 75).finalRadiusMax();
            GameSettings atMax = settings(shape.boundary(), 4, StormPace.NORMAL, max);
            atMax.setLocationVisibility(LocationVisibility.EXACT);
            atMax.validate();
            GameSettings overMax = settings(shape.boundary(), 4, StormPace.NORMAL, max + 1);
            overMax.setLocationVisibility(LocationVisibility.EXACT);
            assertThrows(IllegalArgumentException.class, overMax::validate, shape.name());
        }
    }
}
