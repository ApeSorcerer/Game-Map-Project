package com.softwareProject.game_map.adapters.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.softwareProject.game_map.application.ports.LoginAttemptTracker;

/**
 * {@link LoginAttemptTracker} that keeps failure counts in memory.
 * <p>
 * A key is locked out once it has 5 failures within 15 minutes of its first failure, and stays locked out until
 * those 15 minutes are up. Counts are lost when the application restarts and aren't shared between servers.
 */
@Component
public class InMemoryLoginAttemptTracker implements LoginAttemptTracker {

    /** Failures within the window that lock a key out. */
    static final int MAX_FAILURES = 5;
    /** How long after a key's first failure its failures count; any lockout ends with it. */
    static final Duration WINDOW = Duration.ofMinutes(15);
    // Past this many tracked usernames, stale ones are dropped so the map can't grow without bound.
    private static final int PRUNE_THRESHOLD = 10_000;

    private record Failures(int count, Instant firstAt) {}

    private final Map<String, Failures> failures = new ConcurrentHashMap<>();
    private final Clock clock;

    /** Creates a tracker using the system clock. */
    @Autowired
    public InMemoryLoginAttemptTracker() {
        this(Clock.systemUTC());
    }

    /**
     * Creates a tracker with a given clock, so tests can control the time.
     *
     * @param clock the clock the window is measured against
     */
    InMemoryLoginAttemptTracker(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean isLockedOut(String username) {
        Failures current = failures.get(username);
        return current != null && !isStale(current, clock.instant()) && current.count() >= MAX_FAILURES;
    }

    @Override
    public void recordFailure(String username) {
        Instant now = clock.instant();
        failures.compute(username, (name, current) ->
                current == null || isStale(current, now) ? new Failures(1, now) : new Failures(current.count() + 1, current.firstAt()));

        if (failures.size() > PRUNE_THRESHOLD) {
            failures.values().removeIf(entry -> isStale(entry, now));
        }
    }

    @Override
    public void reset(String username) {
        failures.remove(username);
    }

    private static boolean isStale(Failures entry, Instant now) {
        return !now.isBefore(entry.firstAt().plus(WINDOW));
    }
}
