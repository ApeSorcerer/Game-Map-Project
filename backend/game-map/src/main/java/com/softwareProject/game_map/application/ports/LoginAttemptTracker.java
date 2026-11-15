package com.softwareProject.game_map.application.ports;

/** Counts failed sign-ins per username so passwords can't be guessed by trying many in a row. */
public interface LoginAttemptTracker {

    boolean isLockedOut(String username);

    void recordFailure(String username);

    void reset(String username);
}
