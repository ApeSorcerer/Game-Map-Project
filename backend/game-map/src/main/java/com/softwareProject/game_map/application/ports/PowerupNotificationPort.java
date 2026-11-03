package com.softwareProject.game_map.application.ports;

import com.softwareProject.game_map.domain.model.Powerup;

public interface PowerupNotificationPort {

    void powerupActivated(
            String roomCode,
            long playerId,
            Powerup powerup,
            int durationSeconds
    );

    void powerupEnded(
            String roomCode,
            long playerId,
            Powerup powerup,
            int cooldownSeconds
    );
}