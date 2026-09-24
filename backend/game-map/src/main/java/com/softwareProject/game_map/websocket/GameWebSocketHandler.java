package com.softwareProject.game_map.websocket;

import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;


public class GameWebSocketHandler extends TextWebSocketHandler {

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

