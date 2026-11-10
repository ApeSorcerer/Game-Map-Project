package com.softwareProject.game_map.domain.model.storm;

import com.softwareProject.game_map.domain.model.GameBoundary;
import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.LocationVisibility;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.softwareProject.game_map.domain.model.storm.BoundaryGeometryTest.*;
import static com.softwareProject.game_map.domain.model.storm.StormPlanTest.START;
import static com.softwareProject.game_map.domain.model.storm.StormPlanTest.drawnBlob;
import static com.softwareProject.game_map.domain.model.storm.StormPlanTest.settings;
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

    // Worked by hand: a 500 m circle shrinking once to 75 m. Zone 0 is the circle itself, so the wall drops
    // 425 m, plus up to 425 m more if the final zone lands off-centre.
    @Test
    void oneShrinkOnACircleByHand() {
        StormPreview preview = StormPreview.of(circle(500), 1, 75);
        assertEquals(30, preview.finalRadiusMin());
        assertEquals(450, preview.finalRadiusMax());
        // NORMAL: 300 s grace; 425 m at 1 m/s outlasts the 120 s shrink; slowest 850 s (+1 ms rounding guard)
        assertEquals(new StormPreview.PaceEstimate(StormPace.NORMAL, 300, 725, 1151), preview.paces().get(1));
        // TEST: 10 s grace; 425 m at 20 m/s = 21.25 s, rounded out to whole seconds
        assertEquals(new StormPreview.PaceEstimate(StormPace.TEST, 10, 31, 53), preview.paces().get(3));
        assertEquals(List.of(StormPace.values()), preview.paces().stream().map(StormPreview.PaceEstimate::pace).toList());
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

    // "Use the largest" (missing, non-finite or <= 0) and anything above the largest give the same estimate.
    @Test
    void finalRadiusIsClampedToTheLargest() {
        StormPreview largest = StormPreview.of(lShape(), 3, Double.NaN);
        assertEquals(largest, StormPreview.of(lShape(), 3, 0));
        assertEquals(largest, StormPreview.of(lShape(), 3, 1e6));
        assertNotEquals(largest, StormPreview.of(lShape(), 3, 30));
    }

    @Test
    void tooNarrowAreaStillPreviews() {
        // 60 m wide strip: inscribed radius 30, so the largest final radius (27) is below the minimum (30)
        StormPreview preview = StormPreview.of(polygon(0, 0, 800, 0, 800, 60, 0, 60), 4, 75);
        assertTrue(preview.finalRadiusMax() < preview.finalRadiusMin());
        assertEquals(4, preview.paces().size());
    }

    @Test
    void rejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> StormPreview.of(null, 4, 75));
        assertThrows(IllegalArgumentException.class, () -> StormPreview.of(circle(10), 4, 75));
        assertThrows(IllegalArgumentException.class, () -> StormPreview.of(square(), 0, 75));
        assertThrows(IllegalArgumentException.class, () -> StormPreview.of(square(), GameSettings.MAX_STORM_PHASES + 1, 75));
    }
}
