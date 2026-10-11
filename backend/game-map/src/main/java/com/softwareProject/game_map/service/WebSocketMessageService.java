package com.softwareProject.game_map.service;

import com.softwareProject.game_map.model.PlayerSession;
import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.model.WebSocketMessage;
import com.softwareProject.game_map.websocket.GameWebSocketHandler;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import tools.jackson.databind.ObjectMapper;


@Service
public class WebSocketMessageService {
    private final ObjectMapper objectMapper;
    private final RoomManager roomManager;

    public WebSocketMessageService(ObjectMapper objectMapper, RoomManager roomManager) {
        this.objectMapper = objectMapper;
        this.roomManager = roomManager;
    }
    public void broadcastLobbyUpdate(String roomCode, Room room) throws Exception {
        WebSocketMessage message = new WebSocketMessage("LOBBY_UPDATE", room);
        String json = objectMapper.writeValueAsString(message);
        TextMessage textMessage = new TextMessage(json);
        broadcastToRoom(roomCode, textMessage);
    }
    public void broadcastToRoom(String roomCode, TextMessage message) throws Exception {

        Room room = roomManager.getRoom(roomCode);
        if (room == null) return;

        for (PlayerSession client : room.getSessions().values()) {
            if (client.getSession().isOpen()) {
                sendMessage(client, message);
            }
        }
    }
    public void sendToPlayer(String roomCode, long playerId, TextMessage message) throws Exception {
        Room room = roomManager.getRoom(roomCode);

        if (room == null) return;

        PlayerSession client = room.getSessions().get(playerId);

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
