package com.softwareProject.game_map.service;

import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.model.WebSocketMessage;
import com.softwareProject.game_map.websocket.GameWebSocketHandler;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import tools.jackson.databind.ObjectMapper;


@Service
public class WebSocketMessageService {
    private final GameWebSocketHandler webSocketHandler;
    private final ObjectMapper objectMapper;

    public WebSocketMessageService(GameWebSocketHandler webSocketHandler, ObjectMapper objectMapper){
        this.webSocketHandler = webSocketHandler;
        this.objectMapper = objectMapper;
    }
    public void broadcastLobbyUpdate(String roomCode, Room room) throws Exception {

        WebSocketMessage message =
                new WebSocketMessage("LOBBY_UPDATE", room);
        String json = objectMapper.writeValueAsString(message);
        TextMessage textMessage = new TextMessage(json);
        webSocketHandler.broadcastToRoom(roomCode, textMessage);
    }
}
