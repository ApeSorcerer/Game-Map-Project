package com.softwareProject.game_map.adapters.websocket;

import com.softwareProject.game_map.application.ports.RoomUpdateNotifier;
import com.softwareProject.game_map.domain.model.Room;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class WebSocketRoomUpdateNotifier implements RoomUpdateNotifier {

    private static final Logger logger = LoggerFactory.getLogger(WebSocketRoomUpdateNotifier.class);

    private final WebSocketMessageService webSocketMessageService;

    public WebSocketRoomUpdateNotifier(WebSocketMessageService webSocketMessageService) {
        this.webSocketMessageService = webSocketMessageService;
    }

    @Override
    public void notifyRoomUpdated(String roomCode, Room room) {
        try {
            webSocketMessageService.broadcastLobbyUpdate(roomCode, room);
        } catch (Exception e) {
            logger.error("Failed to broadcast room update for {}", roomCode, e);
        }
    }

    @Override
    public void notifyGameEnded(String roomCode, Room room) {
        try {
            webSocketMessageService.broadcastGameEnded(roomCode);
        } catch (Exception e) {
            logger.error("Failed to broadcast game end for {}", roomCode, e);
        }
    }
}
