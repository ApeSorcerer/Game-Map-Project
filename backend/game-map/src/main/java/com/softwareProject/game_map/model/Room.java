package com.softwareProject.game_map.model;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class Room {
    GameSettings settings;
    ArrayList<Player> players;
    private Player host;
    String roomCode;
    boolean started = false;

    @JsonIgnore
    private Map<Long, PlayerSession> sessions = new ConcurrentHashMap<>();

    public Room(Player host, String roomCode){
        players = new ArrayList<>();
        this.host = host;
        this.roomCode = roomCode;
        players.add(host);

    }
    public Map<Long, PlayerSession> getSessions() { //id to socket session
        return sessions;
    }
    public void applySettings(GameSettings settings){
        this.settings = settings;
    }
    public GameSettings getSettings(){
        return settings;
    }
    public void addPlayer(Player player){
        players.add(player);
    }
    public String getRoomCode(){
        return roomCode;
    }
    public Player getHost(){
        return host;
    }
    public ArrayList<Player> getPlayers(){
        return players;
    }
    public Player getPlayer(long id){
        for (Player player : players) {
            if (player.getId() == id) {
                return player;
            }
        }
        return null;
    }

    public boolean isStarted() {
        return started;
    }
    public void setStarted(boolean started) {
        this.started = started;
    }

}
