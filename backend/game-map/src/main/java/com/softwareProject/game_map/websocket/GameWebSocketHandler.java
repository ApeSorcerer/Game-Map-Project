package com.softwareProject.game_map.websocket;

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
    private final Map<String, List<WebSocketSession>> rooms = new HashMap<>();

    public GameWebSocketHandler(RoomManager roomManager){
        this.roomManager = roomManager;
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message)throws Exception{

        String path = session.getUri().getPath();
        String roomCode = path.substring(path.lastIndexOf("/") + 1);

        List<WebSocketSession> clients = rooms.get(roomCode);
        for (WebSocketSession client : clients){
            client.sendMessage(message); // temp comment - Postman recieves when client 1 sends message to server, the server sends message to client 2
        }

    }
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception{
        System.out.println("Session URI: " + session.getUri()); // getUri() may be null so need to handle exception
        String path = session.getUri().getPath();
        String roomCode = path.substring(path.lastIndexOf("/") + 1); // Returns filtered roomcode after backslash
        System.out.println("Room Code : " + roomCode);
        if (!rooms.containsKey(roomCode)){
            rooms.put(roomCode,new ArrayList<>());
        }
        rooms.get(roomCode).add(session);
        System.out.println(rooms.get(roomCode).size()); // (for testing)
    }
    public void afterConnectionClosed(WebSocketSession session) throws Exception{
    }
}

