package com.softwareProject.game_map.model;

import org.springframework.web.socket.WebSocketSession;

public class PlayerSession {
    private Player player;
    private WebSocketSession session;

    public PlayerSession(Player player, WebSocketSession session){
        this.player = player;
        this.session = session;
    }
    public Player getPlayer(){
        return player;
    }
    public WebSocketSession getSession(){
        return session;
    }
}
