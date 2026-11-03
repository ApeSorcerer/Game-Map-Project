package com.softwareProject.game_map.application.ports;

public interface PowerupStateRepository {
    boolean isActive(String roomCode, long playerId);

    void removePlayer(String roomCode, long playerId);

    void removeRoom(String roomCode);

    long activate(String roomCode, long playerId, int duration, int cooldown);

    boolean end(String roomCode, long playerId, long activation);
}
