package com.softwareProject.game_map.websocket;

import com.softwareProject.game_map.model.Player;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

public class PlayerSession {
    private Player player;
    private WebSocketSession session;

    public PlayerSession(Player player, WebSocketSession session){
        this.player = player;
        this.session = new ConcurrentWebSocketSessionDecorator(
                session,
                5000,
                1024 * 1024
        );
    }
    public Player getPlayer(){
        return player;
    }
    public WebSocketSession getSession(){
        return session;
    }
}
