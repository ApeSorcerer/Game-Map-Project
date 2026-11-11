package com.softwareProject.game_map.adapters.websocket;

import com.softwareProject.game_map.domain.model.Room;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import tools.jackson.databind.ObjectMapper;


@Service
public class WebSocketMessageService {
    private final ObjectMapper objectMapper;
    private final RoomConnectionRegistry connections;

    public WebSocketMessageService(ObjectMapper objectMapper, RoomConnectionRegistry connections) {
        this.objectMapper = objectMapper;
        this.connections = connections;
    }
    public void broadcastLobbyUpdate(String roomCode, Room room) throws Exception {
        WebSocketMessage message = new WebSocketMessage("LOBBY_UPDATE", room);
        String json = objectMapper.writeValueAsString(message);
        TextMessage textMessage = new TextMessage(json);
        broadcastToRoom(roomCode, textMessage);
    }
    public void broadcastGameEnded(String roomCode) throws Exception {
        String json = objectMapper.writeValueAsString(new WebSocketMessage("GAME_END", null));
        broadcastToRoom(roomCode, new TextMessage(json));
    }
    public void broadcastToRoom(String roomCode, TextMessage message) throws Exception {

        for (RoomConnectionRegistry.Connection client : connections.getRoomConnections(roomCode)) {
            if (client.session().isOpen()) {
                sendMessage(client.session(), message);
            }
        }
    }
    public void sendToPlayer(String roomCode, long playerId, TextMessage message) throws Exception {
        RoomConnectionRegistry.Connection client = connections.get(roomCode, playerId);

        if (client != null && client.session().isOpen()) {
            sendMessage(client.session(), message);
        }
    }
    private void sendMessage(org.springframework.web.socket.WebSocketSession session, TextMessage message) throws Exception {
        synchronized (session) {
            if (session.isOpen()) {
                session.sendMessage(message);
            }
        }
    }

}
