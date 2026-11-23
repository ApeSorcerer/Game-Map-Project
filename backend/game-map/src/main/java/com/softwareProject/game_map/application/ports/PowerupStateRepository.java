package com.softwareProject.game_map.application.ports;

import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.model.Powerup;

/** Defines storage operations for power-up activation and cooldown state. */
public interface PowerupStateRepository {
    /** Summarizes whether a power-up is active or pending and its remaining times. */
    record Status(boolean active, boolean waitingForVisibility, long activeSecondsRemaining, long cooldownSecondsRemaining) {}

    /** Returns whether the player's power-up is active or pending. */
    boolean isActive(String roomCode, PlayerId playerId, Powerup powerup);

    /** Returns the player's current power-up status. */
    Status status(String roomCode, PlayerId playerId, Powerup powerup);

    /** Removes a player's power-up state from a room. */
    void removePlayer(String roomCode, PlayerId playerId);

    /** Removes all power-up state for a room. */
    void removeRoom(String roomCode);

    /** Creates an activation if the power-up is available and returns its ID. */
    long activate(String roomCode, PlayerId playerId, Powerup powerup, int duration, int cooldown);

    /** Starts the duration clock for a pending activation and returns its ID. */
    long startDuration(String roomCode, PlayerId playerId, Powerup powerup);

    /** Ends the specified activation while preserving its cooldown. */
    boolean end(String roomCode, PlayerId playerId, Powerup powerup, long activation);
}
