package com.softwareProject.game_map.websocket;

import com.softwareProject.game_map.model.Player;
import com.softwareProject.game_map.model.PlayerSession;
import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.service.RoomManager;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Component
public class GameWebSocketHandler extends TextWebSocketHandler {
    private final RoomManager roomManager;
    private final Map<String, List<PlayerSession>> rooms = new HashMap<>();

    public GameWebSocketHandler(RoomManager roomManager) {
        this.roomManager = roomManager;
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {

        String path = session.getUri().getPath();
        String[] parts = path.split("/");
        String roomCode = parts[2];

        broadcastToRoom(roomCode, message);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String path = session.getUri().getPath();
        String[] parts = path.split("/");
        String roomCode = parts[2];
        long playerId = Long.parseLong(parts[3]);
        System.out.println("Room Code :  " + roomCode + "\n Player ID: " + playerId);
        if (!rooms.containsKey(roomCode)) {
            rooms.put(roomCode, new ArrayList<>());
        }
        Room room = roomManager.getRoom(roomCode);
        Player player = room.getPlayer(playerId);
        PlayerSession playerSession = new PlayerSession(player, session);
        rooms.get(roomCode).add(playerSession);
    }

    public void afterConnectionClosed(WebSocketSession session) throws Exception {
    }

    public void broadcastToRoom(String roomCode, TextMessage message) throws Exception {
        List<PlayerSession> clients = rooms.get(roomCode);

        if (clients == null) {
            return;
        }
        for (PlayerSession client : clients) {
            if (client.getSession().isOpen()) {
                client.getSession().sendMessage(message);
            }
        }
    }
}

