package com.softwareProject.vantage.application.ports;

public interface LoginAttemptTracker {

    boolean isLockedOut(String key);

    void recordFailure(String key);

    void reset(String key);
}
