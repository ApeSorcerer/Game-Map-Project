package com.softwareProject.game_map.adapters;

import com.softwareProject.game_map.application.ports.PowerupStateRepository;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

// In-memory UAV activation and cooldown state, keyed by room and player.
// not sure how to change when we add more power ups. one of these registries for each one or one power up registry for
// all of them? Worth thinking about for optimization
@Service
public class UavStateRegistry implements PowerupStateRepository {
    public record Key(String roomCode, long playerId) {}

    private static final class State {
        Instant expiresAt;
        Instant cooldownExpiresAt;
        long activation;
    }

    private final ConcurrentHashMap<Key, State> states = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public synchronized long activate(String roomCode, long playerId, int duration, int cooldown) {
        Key key = new Key(roomCode, playerId);
        State state = states.computeIfAbsent(key, ignored -> new State());
        Instant now = Instant.now();
        if (state.expiresAt != null && now.isBefore(state.expiresAt)) return -1;
        if (state.cooldownExpiresAt != null && now.isBefore(state.cooldownExpiresAt)) return -1;
        long activation = sequence.incrementAndGet();
        state.activation = activation;
        state.expiresAt = now.plusSeconds(duration);
        state.cooldownExpiresAt = state.expiresAt.plusSeconds(cooldown);
        return activation;
    }
    @Override
    public synchronized boolean isActive(String roomCode, long playerId) {
        State state = states.get(new Key(roomCode, playerId));
        return state != null && state.expiresAt != null && Instant.now().isBefore(state.expiresAt);
    }
    public synchronized boolean end(String roomCode, long playerId, long activation) {
        State state = states.get(new Key(roomCode, playerId));
        if (state == null || state.activation != activation || state.expiresAt == null) return false;
        state.expiresAt = null;
        return true;
    }
    public void removePlayer(String roomCode, long playerId) {
        states.remove(new Key(roomCode, playerId));
    }
    public void removeRoom(String roomCode) {
        states.keySet().removeIf(k -> k.roomCode().equals(roomCode));
    }
}
