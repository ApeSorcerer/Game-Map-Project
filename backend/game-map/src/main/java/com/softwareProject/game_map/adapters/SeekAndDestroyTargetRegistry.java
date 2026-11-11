package com.softwareProject.game_map.adapters;

import com.softwareProject.game_map.application.ports.SeekAndDestroyTargetRepository;
import com.softwareProject.game_map.domain.model.PlayerId;
import org.springframework.stereotype.Service;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SeekAndDestroyTargetRegistry implements SeekAndDestroyTargetRepository {
    private record Key(String roomCode, long playerId) {}

    private final ConcurrentHashMap<Key, Target> targets = new ConcurrentHashMap<>();

    @Override
    public void setTarget(String roomCode, PlayerId seekerId, PlayerId targetId, long activationId) {
        targets.put(new Key(roomCode, seekerId.value()), new Target(targetId, activationId));
    }

    @Override
    public Target getTarget(String roomCode, PlayerId seekerId) {
        return targets.get(new Key(roomCode, seekerId.value()));
    }

    @Override
    public void clearTarget(String roomCode, PlayerId seekerId, long activationId) {
        targets.computeIfPresent(new Key(roomCode, seekerId.value()), (key, target) ->
                target.activationId() == activationId ? null : target);
    }

    @Override
    public void removePlayer(String roomCode, PlayerId playerId) {
        targets.entrySet().removeIf(entry -> entry.getKey().roomCode().equals(roomCode)
                && (entry.getKey().playerId() == playerId.value()
                || entry.getValue().playerId().equals(playerId)));
    }

    @Override
    public void removeRoom(String roomCode) {
        targets.keySet().removeIf(key -> key.roomCode().equals(roomCode));
    }
}
