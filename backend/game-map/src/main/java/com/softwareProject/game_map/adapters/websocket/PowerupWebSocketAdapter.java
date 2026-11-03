package com.softwareProject.game_map.adapters.websocket;

import tools.jackson.databind.ObjectMapper;
import com.softwareProject.game_map.application.ports.PowerupNotificationPort;
import com.softwareProject.game_map.domain.model.Powerup;
import com.softwareProject.game_map.adapters.websocket.WebSocketMessageService;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;

import java.util.HashMap;
import java.util.Map;

@Component
public class PowerupWebSocketAdapter implements PowerupNotificationPort {

    private final WebSocketMessageService webSocketMessageService;
    private final ObjectMapper objectMapper;

    public PowerupWebSocketAdapter(
            WebSocketMessageService webSocketMessageService,
            ObjectMapper objectMapper
    ) {
        this.webSocketMessageService = webSocketMessageService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void powerupActivated(
            String roomCode,
            long playerId,
            Powerup powerup,
            int durationSeconds
    ) {

        Map<String, Object> response = new HashMap<>();

        response.put("type", "POWERUP_RESULT");
        response.put("success", true);
        response.put("powerUpType", powerup.name());
        response.put("durationSeconds", durationSeconds);

        send(roomCode, playerId, response);
    }

    @Override
    public void powerupEnded(
            String roomCode,
            long playerId,
            Powerup powerup,
            int cooldownSeconds
    ) {

        Map<String, Object> response = new HashMap<>();

        response.put("type", "POWERUP_ENDED");
        response.put("powerUpType", powerup.name());
        response.put("cooldown", cooldownSeconds);

        send(roomCode, playerId, response);
    }

    private void send(
            String roomCode,
            long playerId,
            Map<String, Object> response
    ) {
        try {
            String json = objectMapper.writeValueAsString(response);

            webSocketMessageService.sendToPlayer(
                    roomCode,
                    playerId,
                    new TextMessage(json)
            );

        } catch (Exception e) {
            throw new RuntimeException(
                    "Failed to send powerup notification", e
            );
        }
    }
}