package com.softwareProject.game_map.adapters.websocket;

public class WebSocketMessage {
    private String type;
    private Object data;

    public WebSocketMessage(String type, Object data){
        this.type = type;
        this.data = data;
    }
    public String getType(){
        return type;
    }
    public Object getData(){
        return data;
    }
}
