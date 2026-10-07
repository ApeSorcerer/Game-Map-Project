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
    public void applySettings(GameSettings newSettings){
        if (settings != null && newSettings.getBoundary() == null) {
            newSettings.setBoundary(settings.getBoundary());
        }
        this.settings = newSettings;
    }
    public void setBoundary(GameBoundary boundary) {
        if (settings == null) {
            settings = new GameSettings();
        }
        settings.setBoundary(boundary);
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


}
