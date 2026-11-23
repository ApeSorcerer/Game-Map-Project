package com.softwareProject.game_map.domain.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
* Represents a multiplayer game room and manages its operations.
 * <p>A single room contains players, teams, settings and a host,
 * enforcing domain rules like host-only operations, limits and team assignments with settings game progression</p>
 */
public class Room {
    private GameSettings settings;
    private final List<Player> players;
    private Player host;
    private RoomCode roomCode;
    private boolean started;

    private Map<TeamId, Team> teams = new ConcurrentHashMap<>();

    /**
     * Creates a game room with the passed host and room code as arguments.
     * Host is added as the first player automatically when room is created
     * @param host the player hosting the room
     * @param roomCode the unique identity of a room
     */
    public Room(Player host, RoomCode roomCode) {
        validatePlayer(host);

        if (roomCode == null) {
            throw new IllegalArgumentException("Room code is required");
        }

        this.host = host;
        this.roomCode = roomCode;
        this.players = new ArrayList<>();

        this.settings = new GameSettings();
        this.settings.setLocationVisibility(LocationVisibility.EXACT);

        players.add(host);
    }
    /*
    public static Room restore(Player host, RoomCode roomCode, List<Player> players,
                               Map<Long, Team> teams, GameSettings settings, boolean started) {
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
        return room;
    }
    */

    /**
     * Reconstructs a room from a previously persisted state.
     * <p>
     *     Validates player identities, team assignments, settings and constraints before restoring room.
     * </p>
     * @param host Original room host
     * @param roomCode Room identifier
     * @param players Saved players
     * @param teams Saved teams
     * @param settings Save game settings
     * @param started If the game has started already
     * @return Constructed room
     * @throws IllegalArgumentException if the persisted state is not valid
     */
    public static Room restore(Player host, RoomCode roomCode, List<Player> players,
                               Map<TeamId, Team> teams, GameSettings settings, boolean started) {
        if (host == null || roomCode == null || players == null || teams == null) {
            throw new IllegalArgumentException("Persisted room state is incomplete");
        }

        if (players.isEmpty()) {
            throw new IllegalArgumentException("A room must contain at least one player");
        }

        // Validate players and ensure IDs and names are unique.
        Map<PlayerId, Player> playersById = new HashMap<>();
        Map<String, Player> playersByName = new HashMap<>();

        for (Player player : players) {
            validatePlayer(player);

            if (playersById.putIfAbsent(player.getId(), player) != null) {
                throw new IllegalArgumentException("Duplicate player ID in persisted room");
            }

            String normalizedName = player.getName().trim().toLowerCase();

            if (playersByName.putIfAbsent(normalizedName, player) != null) {
                throw new IllegalArgumentException("Duplicate player name in persisted room");
            }
        }

        // The host must already be present in the player list
        Player restoredHost = playersById.get(host.getId());

        if (restoredHost == null) {
            throw new IllegalArgumentException("Persisted room host is not a room member");
        }

        // Validate teams and ensure their map keys match their IDs.
        Map<TeamId, Team> validatedTeams = new HashMap<>();

        for (Map.Entry<TeamId, Team> entry : teams.entrySet()) {
            TeamId teamId = entry.getKey();
            Team team = entry.getValue();

            if (teamId == null || team == null || !teamId.equals(team.getId())) {
                throw new IllegalArgumentException("Invalid persisted team");
            }

            if (validatedTeams.putIfAbsent(teamId, team) != null) {
                throw new IllegalArgumentException("Duplicate team ID in persisted room");
            }
        }

        // Every player's team assignment must refer to an existing team.
        for (Player player : players) {
            if (player.getTeamId().isAssigned() && !validatedTeams.containsKey(player.getTeamId())) {
                throw new IllegalArgumentException(
                        "Player is assigned to a team that does not exist"
                );
            }
        }

        GameSettings restoredSettings =
                settings == null ? null : new GameSettings(settings);

        if (restoredSettings != null) {
            restoredSettings.validate();

            if (restoredSettings.getPlayerLimit() < players.size()) {
                throw new IllegalArgumentException(
                        "Persisted room exceeds its configured player limit"
                );
            }

            validateTeamSizes(players, validatedTeams, restoredSettings);
        }

        Room room = new Room(restoredHost, roomCode);

        room.players.clear();
        room.players.addAll(players);

        room.teams.putAll(validatedTeams);
        room.settings = restoredSettings;
        room.started = started;

        return room;
    }

    public Map<TeamId, Team> getTeams(){
        return Map.copyOf(teams);
    }

    /**
     * Creates a new team in the room
     * Only the host can create teams
     * @param playerId Player requesting team creation
     * @param name of the new team
     * @return new created team
     * @throws IllegalArgumentException if player is not the host or the team name is not valid
     */
    public synchronized Team createTeam(PlayerId playerId,String name) {
        if (!host.getId().equals(playerId)) {
            throw new IllegalArgumentException("Only the host can create teams");
        }
        if (name == null || name.trim().isBlank()) {
            throw new IllegalArgumentException("Team name is required");
        }
        boolean duplicateName = teams.values().stream().anyMatch(team -> team.getName().equalsIgnoreCase(name.trim()));
        if (duplicateName) {
            throw new IllegalArgumentException("A team with this name already exists");
        }
        long nextId = teams.keySet().stream().mapToLong(TeamId::value).max().orElse(0) + 1;
        TeamId teamId = new TeamId(nextId);
        Team team = new Team(teamId, name);
        teams.put(teamId, team);
        return team;
    }

    /**
     * Assigns player to a team
     * <p>Host can assign any player and other players can only assign themselves if team selection is enabled.
     * Team size limits are enforced.</p>
     * @param senderId player requesting the assignment
     * @param playerId player being assigned
     * @param teamId destination team
     * @throws IllegalArgumentException if assignment violates room rules
     */
    public synchronized void assignPlayerToTeam(PlayerId senderId, PlayerId playerId, TeamId teamId){
        boolean isHost = host.getId().equals(senderId);
        if (!isHost && !senderId.equals(playerId)){
            throw new IllegalArgumentException("Only the host can assign other players");
        }
        if (!isHost && (settings == null || !settings.isPlayersChooseTeams())){
            throw new IllegalArgumentException("Players cannot choose their own teams");
        }
        Player player = getPlayer(playerId);

        if (player == null){
            throw new IllegalArgumentException("Player not found");
        }
        if (!teams.containsKey(teamId)){
            throw new IllegalArgumentException("Team not found");
        }
        int teamSizeLimit = settings == null ? 0: settings.getTeamSize();
        long currentSize = players.stream().filter(member -> member.getTeamId().equals(teamId)).count();
        if (!player.getTeamId().equals(teamId) && teamSizeLimit > 0 && currentSize >= teamSizeLimit){
            throw new IllegalArgumentException("That team is full");
        }
        player.assignToTeam(teamId);
    }
    public synchronized void removePlayerFromTeam(PlayerId playerId){
        Player player = getPlayer(playerId);
        if (player == null){
            throw new IllegalArgumentException("Player not found");
        }
        player.assignToTeam(TeamId.UNASSIGNED);
    }

    /**
     * Updates room's game settings
     * <p>Only host can update game settings, changes are not allowed after game has started</p>
     * @param playerId player requesting update
     * @param settings proposed settings
     * @throws  IllegalArgumentException if player is not the host or settings are not valid
     * @throws IllegalStateException if game has already started
     */
    public synchronized void updateSettings(PlayerId playerId, GameSettings settings){
        if (!host.getId().equals(playerId)){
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
                long currentSize = players.stream().filter(player -> player.getTeamId().equals(team.getId())).count();
                if (currentSize > settings.getTeamSize()){
                    throw new IllegalArgumentException("Team size cannot be lower than the current membership of a team");
                }
            }
        }
        this.settings = new GameSettings(settings);
    }
    public void validatePowerupAllowed(TeamId teamId, Powerup powerup) {

        if (!settings.arePowerupsAllowed()) {
            throw new IllegalStateException("Powerups are not allowed in this game");
        }

        if (!Boolean.TRUE.equals(settings.getAllowedPowerups().get(powerup))) {
            throw new IllegalArgumentException("This powerup is not allowed in this game");
        }
        if (!settings.isPowerupAllowedForTeam(teamId, powerup)) {
            throw new IllegalArgumentException("This powerup is not allowed for your team");
        }
    }

    /** Starts the game
     * <p>Only host can start game and room must have configured settings</p>
     * @param playerId player requesting start of game
     * @throws  IllegalArgumentException if player is not host
     * @throws IllegalStateException if game can't be started
     */
    public synchronized void startGame(PlayerId playerId){
        if (!host.getId().equals(playerId)){
            throw new IllegalArgumentException("Only host can start game");
        }
        if (started){
            throw new IllegalStateException("The game has already started");
        }
        if (settings == null){
            throw new IllegalStateException("The host must save settings before starting the game");
        }
        started = true;
    }
    public boolean isStarted() {
        return started;
    }

    /**
     * Adds player to a room
     * <p> Enforces player limits, unique names and restrictions on joining a game that is already in progress. A player with an existing ID is not added</p>
     * @param player player to add
     * @throws IllegalArgumentException if player name is already used
     * @throws  IllegalStateException if the room is full or joining is disabled
     */
    public synchronized void addPlayer(Player player){
        if (players.stream().anyMatch(p -> p.getId().equals(player.getId()))){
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

    /**
     * Validates if a player can use a powerup during a game
     * @param playerId player using a powerup
     * @param powerup requested powerup
     * @throws IllegalStateException if the game has not started
     * @throws IllegalArgumentException if player or powerup is not valid
     */
    public void validatePowerupUse(PlayerId playerId, Powerup powerup) {
        if (!started) {
            throw new IllegalStateException("Game has not started");
        }

        if (getPlayer(playerId) == null) {
            throw new IllegalArgumentException("Player not found");
        }

        validatePowerupAllowed(getPlayer(playerId).getTeamId(), powerup);
    }

    /**
     * Removes player from room
     * Host cannot be removed in this operation
     * @param playerId Identity of player being removed
     * @throws IllegalArgumentException if player does not exist or is room host
     */
    public synchronized void removePlayer(PlayerId playerId){
        Player player = getPlayer(playerId);
        if (player == null){
            throw new IllegalArgumentException("Player not found");
        }

        //TODO add some mechanism for the host to end the game or transfer ownership of host perms
        if (playerId.equals(host.getId())) {
            throw new IllegalArgumentException(
                    "The host cannot be removed from the room"
            );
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
    public Player getPlayer(PlayerId id){
        for (Player player : players) {
            if (player.getId().equals(id)) {
                return player;
            }
        }
        return null;
    }
    private static void validatePlayer(Player player) {
        if (player == null) {
            throw new IllegalArgumentException("Player is required");
        }
    }
    private static void validateTeamSizes(List<Player> players,
                                          Map<TeamId, Team> teams, GameSettings settings) {
        int teamSizeLimit = settings.getTeamSize();

        if (teamSizeLimit <= 0) {
            return;
        }

        for (Team team : teams.values()) {
            long currentSize = players.stream()
                    .filter(player -> player.getTeamId().equals(team.getId()))
                    .count();

            if (currentSize > teamSizeLimit) {
                throw new IllegalArgumentException(
                        "Team size cannot be lower than the current membership of a team"
                );
            }
        }
    }
}
