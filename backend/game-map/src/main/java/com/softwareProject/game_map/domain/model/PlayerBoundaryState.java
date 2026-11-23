package com.softwareProject.game_map.domain.model;

/**
 * One players position relative to boundar, and an out of bounds timer.
 * <p>
 * Immutable, each location update produces a new state through {@link #next(BoundaryZone, long)}.
 * A player who stays {@link BoundaryZone#OUT} for {@value #REVEAL_DELAY_MILLIS} ms in a row
 * is revealed meaning all other players can see their exact location.
 * 
 * @param zone the zone of the players latest location.
 * @param outSinceMillis when the player went {@code OUT} since epoch (time since Jan 1 1970).
 * @param revealed {@code true} once the player has been out for the full delay.
 */
public record PlayerBoundaryState (BoundaryZone zone, Long outSinceMillis, boolean revealed){
    /*
        Decides wether a player should be revealed
        based on:
        - which BoundaryZone their last location was in.
        - which BoundaryZone thir new location is in.
        - When they went "OUT".
    */
    
        /** How long, in milliseconds a player must be out of bounds before they are revealed. */
    public static final long REVEAL_DELAY_MILLIS = 10000; 

    // Default location before a location has been sent.
    /**
     * Returns the state for a player who hasn't sent a location yet.
     * @return a safe, unrevealed state, no timer running.
     */
    public static PlayerBoundaryState initial() {
        return new PlayerBoundaryState(BoundaryZone.SAFE, null, false);
    }

    /**
     * Returns the state after a new location update.
     * <p>
     * Any zone other than {@link BoundaryZone#OUT} resets the timer and hides player.
     * While out, the timer checks its original start time, so a player is only revealed
     * when being out the for the whole delay without returning.
     * 
     * @param newZone the zone of the new location.
     * @param nowMillis when the update was recieved since epoch.
     * @return the new state.
     */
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
