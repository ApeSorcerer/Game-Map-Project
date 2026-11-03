package com.softwareProject.game_map.application.ports;

import com.softwareProject.game_map.domain.model.PlayerId;

public interface PowerupStateRepository {
    boolean isActive(String roomCode, PlayerId playerId);

    void removePlayer(String roomCode, PlayerId playerId);

    void removeRoom(String roomCode);

    long activate(String roomCode, PlayerId playerId, int duration, int cooldown);

    boolean end(String roomCode, PlayerId playerId, long activation);
}
