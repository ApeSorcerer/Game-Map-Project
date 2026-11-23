package com.softwareProject.game_map.adapters;

import com.softwareProject.game_map.application.ports.PowerupStateRepository;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.model.Powerup;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Stores power-up activation and cooldown state in memory, keyed by room, player, and power-up. */
@Service
public class PowerupStateRegistry implements PowerupStateRepository {
    /** Identifies a power-up state entry. */
    public record Key(String roomCode, long playerId, Powerup powerup) {}

    private static final class State {
        Instant expiresAt;
        Instant cooldownExpiresAt;
        long activation;
        int durationSeconds;
        int cooldownSeconds;
    }

    private final ConcurrentHashMap<Key, State> states = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    @Override
    /** Activates a power-up if it is not active or cooling down, and returns its activation ID. */
    public synchronized long activate(String roomCode, PlayerId playerId, Powerup powerup, int duration, int cooldown) {
        Key key = new Key(roomCode, playerId.value(), powerup);
        State state = states.computeIfAbsent(key, ignored -> new State());
        Instant now = Instant.now();
        if (state.activation != 0 && state.expiresAt == null && state.cooldownExpiresAt == null) return -1;
        if (state.expiresAt != null && now.isBefore(state.expiresAt)) return -1;
        if (state.cooldownExpiresAt != null && now.isBefore(state.cooldownExpiresAt)) return -1;
        long activation = sequence.incrementAndGet();
        state.activation = activation;
        state.expiresAt = null;
        state.cooldownExpiresAt = null;
        state.durationSeconds = duration;
        state.cooldownSeconds = cooldown;
        return activation;
    }

    @Override
    /** Reports whether a power-up is active or waiting for its effect duration to begin. */
    public synchronized boolean isActive(String roomCode, PlayerId playerId, Powerup powerup) {
        State state = states.get(new Key(roomCode, playerId.value(), powerup));
        if (state == null) return false;
        return (state.expiresAt == null && state.cooldownExpiresAt == null)
                || (state.expiresAt != null && Instant.now().isBefore(state.expiresAt));
    }

    @Override
    /** Returns activation and remaining-time information for a player's power-up. */
    public synchronized Status status(String roomCode, PlayerId playerId, Powerup powerup) {
        State state = states.get(new Key(roomCode, playerId.value(), powerup));
        if (state == null) return new Status(false, false, 0, 0);
        Instant now = Instant.now();
        boolean waiting = state.expiresAt == null && state.cooldownExpiresAt == null;
        boolean active = waiting || (state.expiresAt != null && now.isBefore(state.expiresAt));
        long activeSeconds = state.expiresAt == null ? 0 : remainingSeconds(now, state.expiresAt);
        long cooldownSeconds = state.cooldownExpiresAt == null ? 0 : remainingSeconds(now, state.cooldownExpiresAt);
        return new Status(active, waiting, activeSeconds, cooldownSeconds);
    }

    @Override
    /** Starts the duration and cooldown clocks for a pending activation. */
    public synchronized long startDuration(String roomCode, PlayerId playerId, Powerup powerup) {
        State state = states.get(new Key(roomCode, playerId.value(), powerup));
        if (state == null || state.expiresAt != null || state.cooldownExpiresAt != null) return -1;
        Instant now = Instant.now();
        state.expiresAt = now.plusSeconds(state.durationSeconds);
        state.cooldownExpiresAt = state.expiresAt.plusSeconds(state.cooldownSeconds);
        return state.activation;
    }

    private static long remainingSeconds(Instant now, Instant until) {
        return Math.max(0, (long) Math.ceil(Duration.between(now, until).toMillis() / 1000.0));
    }

    @Override
    /** Ends the matching active power-up without clearing its cooldown. */
    public synchronized boolean end(String roomCode, PlayerId playerId, Powerup powerup, long activation) {
        State state = states.get(new Key(roomCode, playerId.value(), powerup));
        if (state == null || state.activation != activation || state.expiresAt == null) return false;
        state.expiresAt = null;
        return true;
    }

    @Override
    /** Removes all power-up state for a player in a room. */
    public void removePlayer(String roomCode, PlayerId playerId) {
        states.keySet().removeIf(k -> k.roomCode().equals(roomCode) && k.playerId() == playerId.value());
    }

    @Override
    /** Removes all power-up state for a room. */
    public void removeRoom(String roomCode) {
        states.keySet().removeIf(k -> k.roomCode().equals(roomCode));
    }
}
