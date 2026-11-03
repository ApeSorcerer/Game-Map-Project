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
            int cooldownSeconds
    );
}
