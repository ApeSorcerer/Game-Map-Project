package com.softwareProject.game_map.service;

import com.softwareProject.game_map.model.GameSettings;
import com.softwareProject.game_map.model.Player;
import com.softwareProject.game_map.model.Powerup;
import com.softwareProject.game_map.model.Room;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Service
public class PowerupsService {
    private RoomManager roomManager;

    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);

    public PowerupsService(RoomManager roomManager) {
        this.roomManager = roomManager;
    }

    public void attemptUsePowerup(long playerId, String roomCode, JsonNode data) {
        Room room = roomManager.rooms.get(roomCode);

        if (room == null) {
            throw new IllegalArgumentException("Room not found");
        }

        GameSettings settings = room.getSettings();

        if (!settings.arePowerupsAllowed()) {
            throw new IllegalStateException("Powerups are not allowed in this game");
        }

        if (data == null || !data.has("powerupType")) {
            throw new IllegalArgumentException("Missing powerupType in request payload");
        }

        Powerup powerup;
        try {
            powerup = Powerup.valueOf(data.get("powerupType").asText());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid powerup type");
        }

        if (settings.getAllowedPowerups().get(powerup).equals(false)) {
            throw new IllegalArgumentException("This power up is not allowed in this game");
        }
        Player player = room.getPlayer(playerId);
        if (player == null) {
            throw new IllegalArgumentException("Player not found");
        }

        switch (powerup) {
            case UAV -> activateUavForPlayer(player, settings);
        }
    }

    private void activateUavForPlayer(Player player, GameSettings settings) {
        int activationId = player.useUav(settings.getUAV_duration_seconds(), settings.getUAV_cooldown_seconds());

        if (activationId == -1) {
            throw new IllegalStateException("UAV is on cooldown or already active");
        }

        int duration = settings.getUAV_duration_seconds();

        //scheduler sets up to end the uav after the duration
        scheduler.schedule(() -> {
                    boolean ended = player.deactivateUav(activationId);

                    if (ended) {
                        // TODO Send UAV_ENDED over WebSocket to the player
                        //  who activated this uav. Figure out a way to revoke
                        //  visibility of 'stale' locations as soon as uav ends.
                    }
                },
                duration,
                TimeUnit.SECONDS
        );

        // TODO Send UAV_ACTIVATED to the requesting player
    }
    @PreDestroy
    public void shutdownScheduler() {
        scheduler.shutdown();
    }

}
