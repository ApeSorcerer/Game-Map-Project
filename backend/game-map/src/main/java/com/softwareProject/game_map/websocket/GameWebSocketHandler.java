package com.softwareProject.game_map.websocket;

import com.softwareProject.game_map.service.RoomManager;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;


@Component
public class GameWebSocketHandler extends TextWebSocketHandler {
    private final RoomManager roomManager;

    public GameWebSocketHandler(RoomManager roomManager){
        this.roomManager = roomManager;
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message)throws Exception{
        System.out.println(message.getPayload());
        session.sendMessage(new TextMessage("hello back"));
    }
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception{
        System.out.println("Connected: " + session.getId());
    }
}

