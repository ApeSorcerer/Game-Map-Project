package com.softwareProject.game_map.domain.model.storm;

/**
 * How fast the storm moves. Each pace sets three times: the grace period before the first
 * shrink, how long the zone holds still between shrinks, and how long one shrink takes.
 */
public enum StormPace {
    RELAXED(600, 300, 240),
    NORMAL(300, 180, 120),
    FAST(120, 90, 60),
    TEST(10, 10, 10);

    /** Time from the start of the game to the first shrink. */
    public final long graceMillis;
    /** Time the zone stays still after each shrink, before the next one. */
    public final long holdMillis;
    /** Time one shrink takes. */
    public final long shrinkMillis;

    /**
     * @param grace  grace period in seconds
     * @param hold   hold between shrinks in seconds
     * @param shrink length of one shrink in seconds
     */
    StormPace(int grace, int hold, int shrink) {
        graceMillis = grace * 1000L;
        holdMillis = hold * 1000L;
        shrinkMillis = shrink * 1000L;
    }
}
