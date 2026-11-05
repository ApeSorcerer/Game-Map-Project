package com.softwareProject.game_map.model;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class Room {
    private GameSettings settings;
    private final List<Player> players;
    private Player host;
    private RoomCode roomCode;
    private boolean started;
    // set at game start when storm mode is on; the plan is regenerated from these, so they are never sent to clients
    private Long stormSeed;
    private Long stormStartedAt;

    private Map<Long, Team> teams = new java.util.concurrent.ConcurrentHashMap<>();

    public Room(Player host, RoomCode roomCode){
        validatePlayer(host);
        players = new ArrayList<>();
        this.host = host;
        this.roomCode = roomCode;
        this.settings = new GameSettings();
        this.settings.setLocationVisibility(LocationVisibility.EXACT);
        players.add(host);

    }

    public static Room restore(Player host, RoomCode roomCode, List<Player> players,
                               Map<Long, Team> teams, GameSettings settings, boolean started,
                               Long stormSeed, Long stormStartedAt) {
        if (host == null || roomCode == null || players == null || teams == null) {
            throw new IllegalArgumentException("Persisted room state is incomplete");
        }
        Room room = new Room(host, roomCode);
        room.players.clear();
        room.players.addAll(players);
        if (room.players.stream().noneMatch(player -> player.getId() == host.getId())) {
            room.players.add(host);
        }
        room.teams = new java.util.concurrent.ConcurrentHashMap<>(teams);
        room.settings = settings == null ? null : new GameSettings(settings);
        room.started = started;
        room.stormSeed = stormSeed;
        room.stormStartedAt = stormStartedAt;
        return room;
    }
    public Map<Long, Team> getTeams(){
        return Map.copyOf(teams);
    }
    public synchronized Team createTeam(String name) {
        if (name == null || name.trim().isBlank()) {
            throw new IllegalArgumentException("Team name is required");
        }
        boolean duplicateName = teams.values().stream().anyMatch(team -> team.getName().equalsIgnoreCase(name.trim()));
        if (duplicateName) {
            throw new IllegalArgumentException("A team with this name already exists");
        }
        long teamId = teams.keySet().stream().mapToLong(Long::longValue).max().orElse(0) + 1;
        Team team = new Team(teamId, name);
        teams.put(teamId, team);
        return team;
    }
    public synchronized void assignPlayerToTeam(long playerId, long teamId){
        Player player = getPlayer(playerId);

        if (player == null){
            throw new IllegalArgumentException("Player not found");
        }
        if (!teams.containsKey(teamId)){
            throw new IllegalArgumentException("Team not found");
        }
        int teamSizeLimit = settings == null ? 0: settings.getTeamSize();
        long currentSize = players.stream().filter(member -> member.getTeamId() == teamId).count();
        if (player.getTeamId() != teamId && teamSizeLimit > 0 && currentSize >= teamSizeLimit){
            throw new IllegalArgumentException("That team is full");
        }
        player.assignToTeam(teamId);
    }
    public synchronized void removePlayerFromTeam(long playerId){
        Player player = getPlayer(playerId);
        if (player == null){
            throw new IllegalArgumentException("Player not found");
        }
        player.assignToTeam(0);
    }
    public synchronized void updateSettings(long playerId, GameSettings settings){
        if (host.getId() != playerId){
            throw new IllegalArgumentException("Only the host can change settings");
        }
        if (started){
            throw new IllegalStateException("Settings cannot be changed after game starts");
        }
        if (settings == null){
            throw new IllegalArgumentException("Settings are required");
        }
        settings.validate();
        if (settings.getPlayerLimit() < players.size()){
            throw new IllegalArgumentException("Player limit cannot be lower than current player count");
        }
        if (settings.getTeamSize() > 0){
            for (Team team : teams.values()) {
                long currentSize = players.stream().filter(player -> player.getTeamId() == team.getId()).count();
                if (currentSize > settings.getTeamSize()){
                    throw new IllegalArgumentException("Team size cannot be lower than the current membership of a team");
                }
            }
        }
        this.settings = new GameSettings(settings);
    }
    public synchronized void startGame(long playerId, long nowMillis, long stormSeed){
        if (host.getId() != playerId){
            throw new IllegalArgumentException("Only host can start game");
        }
        if (started){
            throw new IllegalStateException("The game has already started");
        }
        if (settings == null){
            throw new IllegalStateException("The host must save settings before starting the game");
        }
        started = true;
        if (settings.isStormEnabled() && settings.getBoundary() != null) {
            this.stormSeed = stormSeed;
            this.stormStartedAt = nowMillis;
        }
    }
    /** True when this game runs a storm, i.e. it started with storm mode on. */
    @JsonIgnore
    public boolean hasStorm() {
        return started && stormSeed != null && stormStartedAt != null;
    }
    @JsonIgnore
    public Long getStormSeed() { return stormSeed; }
    @JsonIgnore
    public Long getStormStartedAt() { return stormStartedAt; }
    public boolean isStarted() {
        return started;
    }
    public synchronized void addPlayer(Player player){
        validatePlayer(player);
        if (players.stream().anyMatch(p -> p.getId() == player.getId())){
            return;
        }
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
        if (player == null){
            throw new IllegalArgumentException("Player is required");
        }
        player.validate();
    }
    public synchronized void removePlayer(long playerId){
        Player player = getPlayer(playerId);
        if (player == null){
            throw new IllegalArgumentException("Player not found");
        }
        players.remove(player);
    }
    public GameSettings getSettings(){
        return settings == null ? null : new GameSettings(settings);
    }
    public String getRoomCode(){
        return roomCode.getCode();
    }
    public Player getHost(){
        return host;
    }
    public List<Player> getPlayers(){
        return List.copyOf(players);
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
