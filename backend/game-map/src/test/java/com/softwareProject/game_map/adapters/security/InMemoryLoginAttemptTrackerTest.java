package com.softwareProject.game_map.adapters.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class InMemoryLoginAttemptTrackerTest {

    private static final Instant START = Instant.parse("2026-11-15T12:00:00Z");

    @Test
    void locksAfterTooManyFailuresAndUnlocksWhenTheWindowPasses() {
        InMemoryLoginAttemptTracker tracker = trackerAt(START);
        for (int i = 0; i < InMemoryLoginAttemptTracker.MAX_FAILURES; i++) {
            assertFalse(tracker.isLockedOut("alex"));
            tracker.recordFailure("alex");
        }
        assertTrue(tracker.isLockedOut("alex"));
        assertFalse(tracker.isLockedOut("sam"), "other usernames are unaffected");

        InMemoryLoginAttemptTracker later = trackerAt(START.plus(InMemoryLoginAttemptTracker.WINDOW));
        later.recordFailure("alex");
        assertFalse(later.isLockedOut("alex"));
    }

    @Test
    void aSuccessfulSignInClearsTheCount() {
        InMemoryLoginAttemptTracker tracker = trackerAt(START);
        for (int i = 0; i < InMemoryLoginAttemptTracker.MAX_FAILURES; i++) {
            tracker.recordFailure("alex");
        }

        tracker.reset("alex");

        assertFalse(tracker.isLockedOut("alex"));
    }

    private static InMemoryLoginAttemptTracker trackerAt(Instant now) {
        return new InMemoryLoginAttemptTracker(Clock.fixed(now, ZoneOffset.UTC));
    }
}
