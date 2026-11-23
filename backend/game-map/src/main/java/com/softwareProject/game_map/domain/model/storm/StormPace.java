package com.softwareProject.game_map.domain.model.storm;

/**
 * Grace, hold and shrink times for the storm, in seconds.
 * Keep in sync with STORM_PACES in types.ts.
 */
public enum StormPace {
    RELAXED(600, 300, 240),
    NORMAL(300, 180, 120),
    FAST(120, 90, 60),
    TEST(10, 10, 10);

    /** Time before the first shrink (ms). */
    public final long graceMillis;
    /** Time between shrinks (ms). */
    public final long holdMillis;
    /** Length of one shrink (ms). */
    public final long shrinkMillis;

    StormPace(int grace, int hold, int shrink) {
        graceMillis = grace * 1000L;
        holdMillis = hold * 1000L;
        shrinkMillis = shrink * 1000L;
    }
}
