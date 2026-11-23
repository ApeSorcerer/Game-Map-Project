package com.softwareProject.game_map.adapters.websocket;

import tools.jackson.databind.ObjectMapper;
import com.softwareProject.game_map.application.ports.PowerupNotificationPort;
import com.softwareProject.game_map.domain.model.Powerup;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.adapters.websocket.WebSocketMessageService;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;

import java.util.HashMap;
import java.util.Map;

/** Sends power-up state and lifecycle notifications to players over WebSocket. */
@Component
public class PowerupWebSocketAdapter implements PowerupNotificationPort {

    private final WebSocketMessageService webSocketMessageService;
    private final ObjectMapper objectMapper;

    /** Creates the adapter with WebSocket delivery and JSON serialization services. */
    public PowerupWebSocketAdapter(
            WebSocketMessageService webSocketMessageService,
            ObjectMapper objectMapper
    ) {
        this.webSocketMessageService = webSocketMessageService;
        this.objectMapper = objectMapper;
    }

    @Override
    /** Notifies a player that a power-up request was accepted and is awaiting visibility. */
    public void powerupActivated(
            String roomCode,
            PlayerId playerId,
            Powerup powerup,
            int durationSeconds
    ) {

        Map<String, Object> response = new HashMap<>();

        response.put("type", "POWERUP_RESULT");
        response.put("success", true);
        response.put("powerUpType", powerup.name());
        response.put("durationSeconds", durationSeconds);
        response.put("waitingForVisibility", true);

        send(roomCode, playerId, response);
    }

    @Override
    /** Notifies a player that a power-up effect ended. */
    public void powerupEnded(
            String roomCode,
            PlayerId playerId,
            Powerup powerup,
            int cooldownSeconds,
            PlayerId targetPlayerId
    ) {

        Map<String, Object> response = new HashMap<>();

        response.put("type", "POWERUP_ENDED");
        response.put("powerUpType", powerup.name());
        response.put("cooldown", cooldownSeconds);
        if (targetPlayerId != null) response.put("targetPlayerId", targetPlayerId.value());

        send(roomCode, playerId, response);
    }

    @Override
    /** Sends the current activation, target, and remaining-time state to a player. */
    public void powerupState(String roomCode, PlayerId playerId, Powerup powerup, boolean active, boolean waitingForVisibility,
                             PlayerId targetPlayerId,
                             long activeSecondsRemaining, long cooldownSecondsRemaining) {
        Map<String, Object> response = new HashMap<>();
        response.put("type", "POWERUP_STATE");
        response.put("powerUpType", powerup.name());
        response.put("active", active);
        response.put("waitingForVisibility", waitingForVisibility);
        if (targetPlayerId != null) response.put("targetPlayerId", targetPlayerId.value());
        response.put("activeSecondsRemaining", activeSecondsRemaining);
        response.put("cooldownSecondsRemaining", cooldownSecondsRemaining);
        send(roomCode, playerId, response);
    }

    @Override
    /** Requests fresh player locations from the room. */
    public void requestLocationRefresh(String roomCode, PlayerId requesterId) {
        Map<String, Object> response = new HashMap<>();
        response.put("type", "LOCATION_REFRESH_REQUEST");
        response.put("requesterId", requesterId.value());
        try {
            webSocketMessageService.broadcastToRoom(roomCode,
                    new TextMessage(objectMapper.writeValueAsString(response)));
        } catch (Exception e) {
            throw new RuntimeException("Failed to request fresh player locations", e);
        }
    }

    @Override
    /** Notifies a player that the power-up effect has started. */
    public void powerupStarted(String roomCode, PlayerId playerId, Powerup powerup, int durationSeconds, int cooldownSeconds) {
        Map<String, Object> response = new HashMap<>();
        response.put("type", "POWERUP_ACTIVE");
        response.put("powerUpType", powerup.name());
        response.put("durationSeconds", durationSeconds);
        response.put("cooldownSeconds", cooldownSeconds);
        send(roomCode, playerId, response);
    }

    /** Sends a serialized power-up message to one player. */
    private void send(
            String roomCode,
            PlayerId playerId,
            Map<String, Object> response
    ) {
        try {
            String json = objectMapper.writeValueAsString(response);

            webSocketMessageService.sendToPlayer(
                    roomCode,
                    playerId.value(),
                    new TextMessage(json)
            );

        } catch (Exception e) {
            throw new RuntimeException(
                    "Failed to send powerup notification", e
            );
        }
    }
}
