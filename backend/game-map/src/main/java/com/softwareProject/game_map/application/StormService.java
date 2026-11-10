package com.softwareProject.game_map.application;

import com.softwareProject.game_map.application.ports.ConnectionRegistry;
import com.softwareProject.game_map.application.ports.StormNotificationPort;
import com.softwareProject.game_map.application.ports.TaskScheduler;
import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.model.Room;
import com.softwareProject.game_map.domain.model.storm.StormPlan;
import com.softwareProject.game_map.domain.model.storm.StormSegment;
import com.softwareProject.game_map.domain.model.storm.StormStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runs the storm of every started storm game: tells clients about each new segment as it begins.
 * Clients animate the zone between messages, so there is one message per segment, not a tick.
 *
 * Only the seed and start time are persisted. Plans and timers live in memory and are rebuilt lazily
 * (the plan is deterministic), so a restarted server resumes a room's storm when its first player reconnects.
 */
@Service
public class StormService {
    private static final Logger log = LoggerFactory.getLogger(StormService.class);
    private static final Duration RETRY_DELAY = Duration.ofSeconds(5);

    private record CachedPlan(long seed, long startedAt, StormPlan plan) {}

    private final RoomManager roomManager;
    private final StormNotificationPort notificationPort;
    private final ConnectionRegistry connections;
    private final TaskScheduler taskScheduler;
    private final Clock clock;
    private final Map<String, CachedPlan> plans = new ConcurrentHashMap<>();
    // The pending "segment ends" task of each room, as a token: TaskScheduler can't cancel, so stop() drops the
    // token and the task does nothing when it fires. Guarded by this.
    private final Map<String, Object> timers = new HashMap<>();

    public StormService(RoomManager roomManager, StormNotificationPort notificationPort, ConnectionRegistry connections,
                        TaskScheduler taskScheduler, Clock clock) {
        this.roomManager = roomManager;
        this.notificationPort = notificationPort;
        this.connections = connections;
        this.taskScheduler = taskScheduler;
        this.clock = clock;
    }

    /** The room's storm plan, or null when the game has no storm. */
    public StormPlan planFor(Room room) {
        if (room == null || !room.hasStorm()) return null;
        long seed = room.getStormSeed();
        long startedAt = room.getStormStartedAt();
        CachedPlan cached = plans.compute(room.getRoomCode(), (code, existing) ->
                existing != null && existing.seed() == seed && existing.startedAt() == startedAt
                        ? existing
                        : new CachedPlan(seed, startedAt, StormPlan.create(seed, room.getSettings(), startedAt)));
        return cached.plan();
    }

    /** Announces the first segment to everyone and starts the room's timer. */
    public void onGameStarted(Room room) {
        StormPlan plan = planFor(room);
        if (plan == null) return;
        long now = clock.millis();
        notificationPort.stormState(room.getRoomCode(), plan.segmentAt(now), plan.totalPhases(), now);
        ensureScheduled(room.getRoomCode(), plan);
    }

    /** Catches a (re)connecting player up, and restarts the room's timer if the server restarted. */
    public void onPlayerConnected(Room room, PlayerId playerId) {
        StormPlan plan = planFor(room);
        if (plan == null) return;
        long now = clock.millis();
        notificationPort.stormStateTo(room.getRoomCode(), playerId, plan.segmentAt(now), plan.totalPhases(), now);
        ensureScheduled(room.getRoomCode(), plan);
    }

    /** Stops the room's storm once a leave has closed the room (the host left). */
    public void onPlayerLeft(String roomCode) {
        if (roomManager.getRoom(roomCode) == null) stop(roomCode);
    }

    /**
     * Judges a reported position against the storm and sends the player their STORM_STATUS.
     * Returns the status, or null when the game has no storm.
     */
    public StormStatus checkLocation(Room room, PlayerId playerId, GeoPoint position, double accuracyMeters) {
        StormPlan plan = planFor(room);
        if (plan == null) return null;
        StormStatus status = plan.statusAt(position, accuracyMeters, clock.millis());
        notificationPort.stormStatus(room.getRoomCode(), playerId, status);
        return status;
    }

    public synchronized void stop(String roomCode) {
        timers.remove(roomCode);
        plans.remove(roomCode);
    }

    private synchronized void ensureScheduled(String roomCode, StormPlan plan) {
        if (timers.containsKey(roomCode)) return;
        scheduleEndOf(roomCode, plan.segmentAt(clock.millis()));
    }

    // guarded by this
    private void scheduleEndOf(String roomCode, StormSegment segment) {
        scheduleCheck(roomCode, segment, Duration.ofMillis(Math.max(0, segment.endsAt() - clock.millis())));
    }

    // guarded by this
    private void scheduleCheck(String roomCode, StormSegment ended, Duration delay) {
        Object token = new Object();
        timers.put(roomCode, token);
        taskScheduler.schedule(() -> {
            try {
                onSegmentEnded(roomCode, ended, token);
            } catch (RuntimeException e) {
                // the scheduler drops a task's exceptions; retry so the room's timer can't stay stuck
                log.error("Storm timer for room {} failed; retrying", roomCode, e);
                synchronized (this) {
                    if (current(roomCode, token)) scheduleCheck(roomCode, ended, RETRY_DELAY);
                }
            }
        }, delay);
    }

    // whether `token` is still the room's pending timer, i.e. stop() hasn't run and nothing replaced it
    private boolean current(String roomCode, Object token) {
        return timers.get(roomCode) == token;
    }

    private void onSegmentEnded(String roomCode, StormSegment ended, Object token) {
        synchronized (this) {
            if (!current(roomCode, token)) return;
            // nobody is listening (e.g. everyone closed the app); the next player to connect restarts the timer
            if (!connections.hasConnections(roomCode)) {
                timers.remove(roomCode);
                plans.remove(roomCode);
                return;
            }
        }
        StormPlan plan;
        try {
            plan = planFor(roomManager.getRoom(roomCode));
        } catch (Exception e) {
            // e.g. the database is briefly unreachable; try again shortly rather than losing the room's timer
            log.warn("Could not load room {} for its storm; retrying", roomCode, e);
            synchronized (this) {
                if (current(roomCode, token)) scheduleCheck(roomCode, ended, RETRY_DELAY);
            }
            return;
        }
        if (plan == null) {
            // the room was closed, or a new game reuses the code without a storm
            synchronized (this) {
                if (current(roomCode, token)) stop(roomCode);
            }
            return;
        }
        // never look up a time before the boundary, in case the timer fired a hair early
        long now = clock.millis();
        StormSegment next = plan.segmentAt(Math.max(now, ended.endsAt()));
        synchronized (this) {
            // stop() ran meanwhile, so the room is gone; drop the plan planFor() may have cached again
            if (!current(roomCode, token)) {
                if (!timers.containsKey(roomCode)) plans.remove(roomCode);
                return;
            }
            // the plan has a horizon (a week); past it nothing changes, so stop instead of firing in a loop
            if (next.endsAt() <= ended.endsAt()) {
                timers.remove(roomCode);
                return;
            }
            scheduleEndOf(roomCode, next);
        }
        notificationPort.stormState(roomCode, next, plan.totalPhases(), now);
    }
}
