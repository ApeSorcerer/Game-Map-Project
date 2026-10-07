package com.softwareProject.game_map.model;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.web.socket.WebSocketSession;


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
    @JsonIgnore
    private Map<WebSocketSession, PlayerSession> sessionsToPlayerSessions = new ConcurrentHashMap<>();

    private Map<Long, Team> teams = new ConcurrentHashMap<>();

    public Room(Player host, String roomCode){
        players = new ArrayList<>();
        this.host = host;
        this.roomCode = roomCode;
        players.add(host);

    }
    public Map<Long, PlayerSession> getSessions() { //id to socket session
        return sessions;
    }
    public Map<WebSocketSession, PlayerSession> getSessionsToPlayerSessions() {
        return sessionsToPlayerSessions;
    }
    public Map<Long, Team> getTeams(){
        return teams;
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


}
