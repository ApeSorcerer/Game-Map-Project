package com.softwareProject.game_map.application.ports;

public interface LoginAttemptTracker {

    boolean isLockedOut(String key);

    void recordFailure(String key);

    void reset(String key);
}
