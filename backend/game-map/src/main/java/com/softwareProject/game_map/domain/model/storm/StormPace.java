package com.softwareProject.game_map.domain.model.storm;

// How fast the storm runs. Serialized as the constant's name.
public enum StormPace {
    RELAXED(600, 300, 240, 240, 0.8),
    NORMAL(300, 180, 120, 120, 1.0),
    FAST(120, 90, 60, 60, 1.5),
    TEST(10, 10, 10, 10, 20); // the whole storm in a couple of minutes, for trying it out

    private final int graceSeconds;     // before the first shrink
    private final int holdSeconds;      // wait between shrinks, next circle shown
    private final int shrinkSeconds;    // shortest a shrink may be
    private final int movePauseSeconds; // pause between moves of the final zone
    private final double speedMps;      // fastest the wall moves, and the final zone's speed

    StormPace(int graceSeconds, int holdSeconds, int shrinkSeconds, int movePauseSeconds, double speedMps) {
        this.graceSeconds = graceSeconds;
        this.holdSeconds = holdSeconds;
        this.shrinkSeconds = shrinkSeconds;
        this.movePauseSeconds = movePauseSeconds;
        this.speedMps = speedMps;
    }

    double speedMps() { return speedMps; }
    long graceMillis() { return graceSeconds * 1000L; }
    long holdMillis() { return holdSeconds * 1000L; }
    long movePauseMillis() { return movePauseSeconds * 1000L; }

    // time to cover `metres` at the storm's speed, rounded up to the millisecond
    long travelMillis(double metres) {
        return (long) Math.ceil(metres / speedMps * 1000);
    }

    // a shrink whose wall travels `metres`: at least shrinkSeconds, slower if the wall would outrun the speed
    long shrinkMillis(double metres) {
        return Math.max(shrinkSeconds * 1000L, travelMillis(metres));
    }
}
