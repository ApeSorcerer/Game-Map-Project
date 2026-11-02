package com.softwareProject.game_map.application;

import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.Powerup;
import com.softwareProject.game_map.domain.model.Room;
import com.softwareProject.game_map.adapters.persistence.UavStateRegistry;
import com.softwareProject.game_map.adapters.websocket.WebSocketMessageService;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Service
public class PowerupsService {
    private final RoomManager roomManager;
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
    private final WebSocketMessageService webSocketMessageService;
    private final ObjectMapper objectMapper;
    private final UavStateRegistry uavStates;

    public PowerupsService(RoomManager roomManager,  WebSocketMessageService webSocketMessageService,  ObjectMapper objectMapper,
                           UavStateRegistry uavStates) {
        this.roomManager = roomManager;
        this.webSocketMessageService = webSocketMessageService;
        this.objectMapper = objectMapper;
        this.uavStates = uavStates;
    }

    public void attemptUsePowerup(long playerId, String roomCode, JsonNode data) {
        Room room = roomManager.getRoom(roomCode);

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

        if (!Boolean.TRUE.equals(settings.getAllowedPowerups().get(powerup))) {
            throw new IllegalArgumentException("This power up is not allowed in this game");
        }

        Player player = room.getPlayer(playerId);

        if (player == null) {
            throw new IllegalArgumentException("Player not found");
        }

        switch (powerup) {
            case UAV -> activateUavForPlayer(player, roomCode, settings);
        }
    }

    private void activateUavForPlayer(Player player, String roomCode, GameSettings settings) {
        long activationId = uavStates.activate(roomCode, player.getId(), settings.getUAV_duration_seconds(), settings.getUAV_cooldown_seconds());

        if (activationId == -1) {
            throw new IllegalStateException("UAV is on cooldown or already active");
        }

        int duration = settings.getUAV_duration_seconds();

        //scheduler sets up to end the uav after the duration
        scheduler.schedule(() -> {
                    boolean ended = uavStates.end(roomCode, player.getId(), activationId);

                    if (ended) {
                        // TODO Send UAV_ENDED over WebSocket to the player
                        //  who activated this uav. Figure out a way to revoke
                        //  visibility of 'stale' locations as soon as uav ends.
                        Map<String, Object> response = new HashMap<>();
                        response.put("type", "POWERUP_ENDED");
                        response.put("powerUpType", Powerup.UAV.name());
                        response.put("cooldown", settings.getUAV_cooldown_seconds());

                        try {
                            String json = objectMapper.writeValueAsString(response);
                            webSocketMessageService.sendToPlayer(roomCode, player.getId(), new TextMessage(json));
                        } catch (Exception e) {
                            throw new RuntimeException("Failed to send POWERUP_ENDED to player", e);
                        }
                    }
                },
                duration,
                TimeUnit.SECONDS
        );

        Map<String, Object> response = new HashMap<>();
        response.put("type", "POWERUP_RESULT");
        response.put("success", true);
        response.put("powerUpType", Powerup.UAV.name());
        response.put("durationSeconds", duration);

        try {
            String json = objectMapper.writeValueAsString(response);
            webSocketMessageService.sendToPlayer(roomCode, player.getId(), new TextMessage(json));
        } catch (Exception e) {
            throw new RuntimeException("Failed to send POWERUP_RESULT to player", e);
        }
    }
    @PreDestroy
    public void shutdownScheduler() {
        scheduler.shutdown();
    }

}
