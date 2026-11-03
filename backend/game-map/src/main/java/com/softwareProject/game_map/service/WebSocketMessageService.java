package com.softwareProject.game_map.service;

import com.softwareProject.game_map.websocket.PlayerSession;
import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.model.WebSocketMessage;
import com.softwareProject.game_map.websocket.WebSocketSessionManager;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;


@Service
public class WebSocketMessageService {
    private final ObjectMapper objectMapper;
    private final WebSocketSessionManager webSocketSessionManager;

    public WebSocketMessageService(ObjectMapper objectMapper, WebSocketSessionManager webSocketSessionManager) {
        this.objectMapper = objectMapper;
        this.webSocketSessionManager = webSocketSessionManager;
    }
    public void broadcastLobbyUpdate(String roomCode, Room room) throws Exception {
        WebSocketMessage message = new WebSocketMessage("LOBBY_UPDATE", room);
        String json = objectMapper.writeValueAsString(message);
        TextMessage textMessage = new TextMessage(json);
        broadcastToRoom(roomCode, textMessage);
    }
    public void broadcastToRoom(String roomCode, TextMessage message) throws Exception {

        for (PlayerSession client : webSocketSessionManager.getRoomSessions(roomCode)) {
            if (client.getSession().isOpen()) {
                sendMessage(client, message);
            }
        }
    }
    public void sendToPlayer(String roomCode, long playerId, TextMessage message) throws Exception {
        PlayerSession client = webSocketSessionManager.getPlayerSession(roomCode,playerId);

        if (client != null && client.getSession().isOpen()) {
            sendMessage(client, message);
        }
    }
    private void sendMessage(PlayerSession client, TextMessage message) throws Exception {
        synchronized (client.getSession()) {
            if (client.getSession().isOpen()) {
                client.getSession().sendMessage(message);
            }
        }
    }

}
