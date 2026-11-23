package com.softwareProject.game_map.application.ports;

import com.softwareProject.game_map.domain.model.Powerup;
import com.softwareProject.game_map.domain.model.PlayerId;

/** Defines notifications and location refresh requests produced by power-up operations. */
public interface PowerupNotificationPort {

    /** Reports that a power-up request was accepted. */
    void powerupActivated(
            String roomCode,
            PlayerId playerId,
            Powerup powerup,
            int durationSeconds
    );

    /** Reports that a power-up effect ended. */
    void powerupEnded(
            String roomCode,
            PlayerId playerId,
            Powerup powerup,
            int cooldownSeconds,
            PlayerId targetPlayerId
    );

    /** Reports a player's current power-up state and remaining times. */
    void powerupState(String roomCode, PlayerId playerId, Powerup powerup, boolean active, boolean waitingForVisibility,
                      PlayerId targetPlayerId,
                      long activeSecondsRemaining, long cooldownSecondsRemaining);

    /** Requests fresh location updates from the room. */
    void requestLocationRefresh(String roomCode, PlayerId requesterId);

    /** Reports that a power-up effect has started. */
    void powerupStarted(String roomCode, PlayerId playerId, Powerup powerup, int durationSeconds, int cooldownSeconds);
}
