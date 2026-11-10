package com.softwareProject.game_map.application.ports;

import com.softwareProject.game_map.domain.model.PlayerId;

public interface ConnectionRegistry {
    void removePlayer(String roomCode, PlayerId playerId);
    void removeRoom(String roomCode);
    boolean hasConnections(String roomCode);
}
