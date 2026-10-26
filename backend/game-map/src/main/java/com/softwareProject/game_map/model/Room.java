package com.softwareProject.game_map.model;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.web.socket.WebSocketSession;


import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class Room {
    private GameSettings settings;
    private ArrayList<Player> players;
    private Player host;
    private RoomCode roomCode;
    private boolean started;

    @JsonIgnore
    private Map<Long, PlayerSession> sessions = new ConcurrentHashMap<>();
    @JsonIgnore
    private Map<WebSocketSession, PlayerSession> sessionsToPlayerSessions = new ConcurrentHashMap<>();

    private Map<Long, Team> teams = new ConcurrentHashMap<>();

    public Room(Player host, RoomCode roomCode){
        validatePlayer(host);
        players = new ArrayList<>();
        this.host = host;
        this.roomCode = roomCode;
        this.settings = new GameSettings();
        this.settings.setLocationVisibility(LocationVisibility.EXACT);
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
    public boolean isStarted() {
        return started;
    }

    public void setStarted(boolean started) {
        this.started = started;
    }

    public synchronized void addPlayer(Player player){
        if (players.stream().anyMatch(p -> p.getId() == player.getId())){
            return;
        }
        validatePlayer(player);
        if (started && (settings == null || !settings.isLetPlayersJoinMidgame())) throw new IllegalStateException("Players cannot join after the game has started.");
        String normalizedName = player.getName().trim();

        if (players.stream().anyMatch(p -> p.getName().trim().equalsIgnoreCase(normalizedName))) {
            throw new IllegalArgumentException("Someone in that room already uses this name.");
        }
        int limit = (settings == null) ? GameSettings.DEFAULT_PLAYER_LIMIT : settings.getPlayerLimit(); //use default if null settings
        if (players.size() >= limit) throw new IllegalStateException("That room is full.");
        players.add(player);
    }
    private static void validatePlayer(Player player) {
        if (player == null
                || player.getName() == null
                || player.getName().trim().isBlank()
                || player.getName().trim().length() > 24){
            throw new IllegalArgumentException("Username must be 1 to 24 characters.");
        }
    }
    public synchronized void removePlayer(long playerId){
        players.removeIf(p -> p.getId() == playerId);
    }
    public GameSettings getSettings(){
        return settings;
    }
    public String getRoomCode(){
        return roomCode.getCode();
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
