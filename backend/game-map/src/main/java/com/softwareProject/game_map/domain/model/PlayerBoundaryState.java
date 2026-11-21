package com.softwareProject.game_map.domain.model;

public record PlayerBoundaryState (BoundaryZone zone, Long outSinceMillis, boolean revealed){
    /*
        Decides wether a player should be revealed
        based on:
        - which BoundaryZone their last location was in.
        - which BoundaryZone thir new location is in.
        - When they went "OUT".
    */
    // 10 seconds
    public static final long REVEAL_DELAY_MILLIS = 10000; 

    // Default location before a location has been sent.
    public static PlayerBoundaryState initial() {
        return new PlayerBoundaryState(BoundaryZone.SAFE, null, false);
    }

    public PlayerBoundaryState next(BoundaryZone newZone, long nowMillis) {
        // new location is back in bounds, resets timer and they are hidden.
        if (newZone != BoundaryZone.OUT) {
            return new PlayerBoundaryState(newZone, null, false);
        }
        // otherwise, theyre out
        // check if timer has started yet, if not set time.
        long since = (outSinceMillis != null) ? outSinceMillis : nowMillis;
        // reveal if timer is past 10 seconds.
        boolean reveal = nowMillis - since >= REVEAL_DELAY_MILLIS;
        // return new revealed playerBoundaryState.
        return new PlayerBoundaryState(BoundaryZone.OUT, since, reveal);
    }
}
