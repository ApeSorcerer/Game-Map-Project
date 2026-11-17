package com.softwareProject.game_map.domain.model.storm;

public enum StormPace {
    // grace, hold, shrink in seconds
    RELAXED(600, 300, 240),
    NORMAL(300, 180, 120),
    FAST(120, 90, 60),
    TEST(10, 10, 10);

    public final long graceMillis;
    public final long holdMillis;
    public final long shrinkMillis;

    StormPace(int grace, int hold, int shrink) {
        graceMillis = grace * 1000L;
        holdMillis = hold * 1000L;
        shrinkMillis = shrink * 1000L;
    }
}
