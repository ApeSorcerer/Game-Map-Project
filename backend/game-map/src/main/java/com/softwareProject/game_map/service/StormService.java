package com.softwareProject.game_map.service;

import com.softwareProject.game_map.model.GeoPoint;
import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.model.storm.StormPlan;
import com.softwareProject.game_map.model.storm.StormSegment;
import com.softwareProject.game_map.model.storm.StormStatus;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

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

    private record CachedPlan(long seed, long startedAt, StormPlan plan) {}

    private final RoomManager roomManager;
    private final WebSocketMessageService webSocketMessageService;
    private final RoomConnectionRegistry connections;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final Map<String, CachedPlan> plans = new ConcurrentHashMap<>();
    // the pending "segment ends" task of each room; guarded by this
    private final Map<String, ScheduledFuture<?>> timers = new HashMap<>();

    public StormService(RoomManager roomManager, WebSocketMessageService webSocketMessageService,
                        RoomConnectionRegistry connections, ObjectMapper objectMapper, Clock clock) {
        this.roomManager = roomManager;
        this.webSocketMessageService = webSocketMessageService;
        this.connections = connections;
        this.objectMapper = objectMapper;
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
        broadcast(room.getRoomCode(), plan.segmentAt(clock.millis()), plan);
        ensureScheduled(room.getRoomCode(), plan);
    }

    /** Catches a (re)connecting player up, and restarts the room's timer if the server restarted. */
    public void onPlayerConnected(Room room, long playerId) {
        StormPlan plan = planFor(room);
        if (plan == null) return;
        try {
            webSocketMessageService.sendToPlayer(room.getRoomCode(), playerId, stateMessage(plan.segmentAt(clock.millis()), plan));
        } catch (Exception e) {
            log.warn("Could not send the storm state to player {} in room {}", playerId, room.getRoomCode(), e);
        }
        ensureScheduled(room.getRoomCode(), plan);
    }

    /** Whether a reported position is in the storm right now, and the way back; null when the game has no storm. */
    public StormStatus statusOf(Room room, GeoPoint position, double accuracyMeters) {
        StormPlan plan = planFor(room);
        return plan == null ? null : plan.statusAt(position, accuracyMeters, clock.millis());
    }

    /** Sends a player their STORM_STATUS. */
    public void sendStatus(String roomCode, long playerId, StormStatus status) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("inStorm", status.inStorm());
        data.put("outsidePlayArea", status.outsidePlayArea());
        data.put("metersToSafety", status.metersToSafety());
        data.put("bearing", status.bearing());
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("type", "STORM_STATUS");
        message.put("data", data);
        try {
            webSocketMessageService.sendToPlayer(roomCode, playerId, new TextMessage(objectMapper.writeValueAsString(message)));
        } catch (Exception e) {
            log.warn("Could not send the storm status to player {} in room {}", playerId, roomCode, e);
        }
    }

    public synchronized void stop(String roomCode) {
        ScheduledFuture<?> timer = timers.remove(roomCode);
        if (timer != null) timer.cancel(false);
        plans.remove(roomCode);
    }

    private synchronized void ensureScheduled(String roomCode, StormPlan plan) {
        ScheduledFuture<?> timer = timers.get(roomCode);
        if (timer != null && !timer.isDone()) return;
        scheduleEndOf(roomCode, plan.segmentAt(clock.millis()));
    }

    // guarded by this
    private void scheduleEndOf(String roomCode, StormSegment segment) {
        long delay = Math.max(0, segment.endsAt() - clock.millis());
        timers.put(roomCode, scheduler.schedule(() -> onSegmentEnded(roomCode, segment), delay, TimeUnit.MILLISECONDS));
    }

    private void onSegmentEnded(String roomCode, StormSegment ended) {
        synchronized (this) {
            // stop() ran meanwhile, so the room is gone
            if (!timers.containsKey(roomCode)) return;
            // nobody is listening (e.g. everyone closed the app); the next player to connect restarts the timer
            if (connections.getRoomConnections(roomCode).isEmpty()) {
                timers.remove(roomCode);
                plans.remove(roomCode);
                return;
            }
        }
        Room room;
        try {
            room = roomManager.getRoom(roomCode);
        } catch (Exception e) {
            // e.g. the database is briefly unreachable; try again shortly rather than losing the room's timer
            log.warn("Could not load room {} for its storm; retrying", roomCode, e);
            synchronized (this) {
                if (timers.containsKey(roomCode)) {
                    timers.put(roomCode, scheduler.schedule(() -> onSegmentEnded(roomCode, ended), 5, TimeUnit.SECONDS));
                }
            }
            return;
        }
        StormPlan plan = planFor(room);
        if (plan == null) {
            // the room was closed, or a new game reuses the code without a storm
            stop(roomCode);
            return;
        }
        // never look up a time before the boundary, in case the timer fired a hair early
        StormSegment current = plan.segmentAt(Math.max(clock.millis(), ended.endsAt()));
        synchronized (this) {
            // stop() ran meanwhile, so the room is gone; drop the plan planFor() may have cached again
            if (!timers.containsKey(roomCode)) {
                plans.remove(roomCode);
                return;
            }
            // the plan has a horizon (a week); past it nothing changes, so stop instead of firing in a loop
            if (current.endsAt() <= ended.endsAt()) {
                timers.remove(roomCode);
                return;
            }
            scheduleEndOf(roomCode, current);
        }
        broadcast(roomCode, current, plan);
    }

    private void broadcast(String roomCode, StormSegment segment, StormPlan plan) {
        try {
            webSocketMessageService.broadcastToRoom(roomCode, stateMessage(segment, plan));
        } catch (Exception e) {
            log.warn("Could not broadcast the storm state to room {}", roomCode, e);
        }
    }

    // the STORM_STATE message
    private TextMessage stateMessage(StormSegment segment, StormPlan plan) {
        Map<String, Object> seg = new LinkedHashMap<>();
        seg.put("index", segment.index());
        seg.put("kind", segment.kind());
        seg.put("startsAt", segment.startsAt());
        seg.put("endsAt", segment.endsAt());
        seg.put("from", segment.from());
        seg.put("to", segment.to());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("serverNow", clock.millis());
        data.put("segment", seg);
        data.put("next", segment.next());
        data.put("phase", segment.phase());
        data.put("totalPhases", plan.totalPhases());
        data.put("moving", segment.moving());
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("type", "STORM_STATE");
        message.put("data", data);
        return new TextMessage(objectMapper.writeValueAsString(message));
    }

    @PreDestroy
    public void shutdownScheduler() {
        scheduler.shutdownNow();
    }
}
