package com.softwareProject.game_map.application.ports;

import com.softwareProject.game_map.domain.model.Powerup;
import com.softwareProject.game_map.domain.model.PlayerId;

public interface PowerupNotificationPort {

    void powerupActivated(
            String roomCode,
            PlayerId playerId,
            Powerup powerup,
            int durationSeconds
    );

    void powerupEnded(
            String roomCode,
            PlayerId playerId,
            Powerup powerup,
            int cooldownSeconds,
            PlayerId targetPlayerId
    );

    void powerupState(String roomCode, PlayerId playerId, Powerup powerup, boolean active, boolean waitingForVisibility,
                      PlayerId targetPlayerId,
                      long activeSecondsRemaining, long cooldownSecondsRemaining);

    void requestLocationRefresh(String roomCode, PlayerId requesterId);

    void powerupStarted(String roomCode, PlayerId playerId, Powerup powerup, int durationSeconds, int cooldownSeconds);
}
