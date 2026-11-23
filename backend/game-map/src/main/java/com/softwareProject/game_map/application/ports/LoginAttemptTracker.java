package com.softwareProject.game_map.application.ports;

/**
 * Counts failed sign-in and registration attempts so repeated guessing can be locked out.
 * <p>
 * Callers choose the key, so attempts can be counted per username, per client, or both.
 */
public interface LoginAttemptTracker {

    /**
     * Tells whether a key has failed too many times recently and should be refused for now.
     *
     * @param key what the attempts are counted against
     * @return {@code true} if attempts for this key should be refused
     */
    boolean isLockedOut(String key);

    /**
     * Records one failed attempt for a key.
     *
     * @param key what the attempt is counted against
     */
    void recordFailure(String key);

    /**
     * Forgets the failures recorded for a key, such as after a successful sign-in.
     *
     * @param key what the attempts were counted against
     */
    void reset(String key);
}
