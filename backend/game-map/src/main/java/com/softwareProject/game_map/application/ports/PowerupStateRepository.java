package com.softwareProject.game_map.application.ports;

import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.model.Powerup;

public interface PowerupStateRepository {
    record Status(boolean active, boolean waitingForVisibility, long activeSecondsRemaining, long cooldownSecondsRemaining) {}

    boolean isActive(String roomCode, PlayerId playerId, Powerup powerup);

    Status status(String roomCode, PlayerId playerId, Powerup powerup);

    void removePlayer(String roomCode, PlayerId playerId);

    void removeRoom(String roomCode);

    long activate(String roomCode, PlayerId playerId, Powerup powerup, int duration, int cooldown);

    long startDuration(String roomCode, PlayerId playerId, Powerup powerup);

    boolean end(String roomCode, PlayerId playerId, Powerup powerup, long activation);
}
