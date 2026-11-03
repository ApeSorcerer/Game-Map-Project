package com.softwareProject.game_map.application.ports;

public interface PowerupStateRepository {
    void removePlayer(String roomCode, long playerId);

    void removeRoom(String roomCode);
}
