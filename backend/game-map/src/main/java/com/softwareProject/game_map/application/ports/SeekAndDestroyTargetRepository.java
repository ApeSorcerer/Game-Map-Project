package com.softwareProject.game_map.application.ports;

import com.softwareProject.game_map.domain.model.PlayerId;

public interface SeekAndDestroyTargetRepository {
    record Target(PlayerId playerId, long activationId) {}

    void setTarget(String roomCode, PlayerId seekerId, PlayerId targetId, long activationId);

    Target getTarget(String roomCode, PlayerId seekerId);

    void clearTarget(String roomCode, PlayerId seekerId, long activationId);

    void removePlayer(String roomCode, PlayerId playerId);

    void removeRoom(String roomCode);
}
