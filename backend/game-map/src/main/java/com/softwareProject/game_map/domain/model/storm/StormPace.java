package com.softwareProject.game_map.domain.model.storm;

// How fast the storm runs. Serialized as the constant's name.
public enum StormPace {
    RELAXED(600, 300, 240, 240, 0.8),
    NORMAL(300, 180, 120, 120, 1.0),
    FAST(120, 90, 60, 60, 1.5),
    TEST(10, 10, 10, 10, 20); // the whole storm in a couple of minutes, for trying it out

    final long graceMillis;          // before the first shrink
    final long holdMillis;           // wait between shrinks, next circle shown
    private final long shrinkMillis; // shortest a shrink may be
    final long movePauseMillis;      // pause between moves of the final zone
    final double speedMps;           // fastest the wall moves, and the final zone's speed

    StormPace(int graceSeconds, int holdSeconds, int shrinkSeconds, int movePauseSeconds, double speedMps) {
        this.graceMillis = graceSeconds * 1000L;
        this.holdMillis = holdSeconds * 1000L;
        this.shrinkMillis = shrinkSeconds * 1000L;
        this.movePauseMillis = movePauseSeconds * 1000L;
        this.speedMps = speedMps;
    }

    // time to cover `metres` at the storm's speed, rounded up to the millisecond
    long travelMillis(double metres) {
        return (long) Math.ceil(metres / speedMps * 1000);
    }

    // a shrink whose wall travels `metres`: at least shrinkMillis, slower if the wall would outrun the speed
    long shrinkMillis(double metres) {
        return Math.max(shrinkMillis, travelMillis(metres));
    }
}
