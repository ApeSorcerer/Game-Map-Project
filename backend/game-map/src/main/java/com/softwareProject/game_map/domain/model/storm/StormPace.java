package com.softwareProject.game_map.domain.model.storm;

/**
 * How fast the storm moves. Each pace sets the grace period before the first shrink, how long
 * the zone holds still between shrinks, and how long one shrink takes. The constants list them
 * in seconds in that order; the frontend copy is {@code STORM_PACES} in {@code types.ts}.
 */
public enum StormPace {
    RELAXED(600, 300, 240),
    NORMAL(300, 180, 120),
    FAST(120, 90, 60),
    TEST(10, 10, 10);

    /** Time from the start of the game to the first shrink, in milliseconds. */
    public final long graceMillis;
    /** Time the zone holds still between two shrinks, in milliseconds. */
    public final long holdMillis;
    /** Time one shrink takes, in milliseconds. */
    public final long shrinkMillis;

    StormPace(int grace, int hold, int shrink) {
        graceMillis = grace * 1000L;
        holdMillis = hold * 1000L;
        shrinkMillis = shrink * 1000L;
    }
}
