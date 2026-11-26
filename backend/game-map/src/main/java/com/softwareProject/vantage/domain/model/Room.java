package com.softwareProject.vantage.domain.model;

import com.softwareProject.vantage.domain.model.storm.StormPlan;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents a multiplayer game room and manages its operations.
 * <p>A room contains players, teams, settings and a host while enforcing domain rules.</p>
 */
public class Room {
    private GameSettings settings;
    private final List<Player> players;
    private Player host;
    private RoomCode roomCode;
    private GameStatus status = GameStatus.LOBBY;
    private Long stormSeed;
    private Long stormStartedAt;

    private Map<TeamId, Team> teams = new ConcurrentHashMap<>();

    /** Creates a room and adds its host as the first player. */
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
    /** Reconstructs a room from persisted state after validating its members and settings. */
    public static Room restore(Player host, RoomCode roomCode, List<Player> players,
                               Map<TeamId, Team> teams, GameSettings settings, GameStatus status) {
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
        room.status = requireStatus(status);

        return room;
    }

    public Map<TeamId, Team> getTeams(){
        return Map.copyOf(teams);
    }
    /** Creates a team; only the host may perform this operation. */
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
    /** Assigns a player to a team under the room's host and team selection rules. */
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
    /** Updates game settings while the room remains in the lobby. */
    public synchronized void updateSettings(PlayerId playerId, GameSettings settings){
        if (!host.getId().equals(playerId)){
            throw new IllegalArgumentException("Only the host can change settings");
        }
        if (status != GameStatus.LOBBY){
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
    /** Checks that a power-up is enabled globally and for the selected team. */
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
    /** Starts the game after checking the host and lobby state. */
    public synchronized void startGame(PlayerId playerId){
        if (!host.getId().equals(playerId)){
            throw new IllegalArgumentException("Only host can start game");
        }
        if (status != GameStatus.LOBBY){
            throw new IllegalStateException("Only a game in the lobby can be started");
        }
        if (settings == null){
            throw new IllegalStateException("The host must save settings before starting the game");
        }
        status = GameStatus.IN_PROGRESS;
        if (settings.isStormEnabled() && settings.getBoundary() instanceof CircleBoundary) {
            stormSeed = ThreadLocalRandom.current().nextLong();
            stormStartedAt = System.currentTimeMillis();
        }
    }
    public synchronized void endGame(PlayerId playerId) {
        if (!host.getId().equals(playerId)) {
            throw new IllegalArgumentException("Only host can end game");
        }
        if (status != GameStatus.IN_PROGRESS) {
            throw new IllegalStateException("Only an in-progress game can be ended");
        }
        status = GameStatus.FINISHED;
    }
    public GameStatus getStatus() {
        return status;
    }
    // no "get" prefix so these aren't sent to clients
    /** Storm seed, null if there is no storm. */
    public Long stormSeed() { return stormSeed; }
    /** Storm start time (epoch ms), null if there is no storm. */
    public Long stormStartedAt() { return stormStartedAt; }
    /** Restores the storm when the room is loaded from the database. */
    public void restoreStorm(Long seed, Long startedAt) {
        this.stormSeed = seed;
        this.stormStartedAt = startedAt;
    }
    /** Returns the storm of the running game, or null if there is none. */
    public StormPlan stormPlan() {
        if (status != GameStatus.IN_PROGRESS || stormSeed == null || stormStartedAt == null
                || settings == null || !(settings.getBoundary() instanceof CircleBoundary circle)) return null;
        return StormPlan.create(circle, settings.getStormPhases(), settings.getStormFinalRadiusMeters(),
                settings.getStormPace(), stormSeed, stormStartedAt);
    }
    /** Adds a player while enforcing room status, uniqueness and capacity rules. */
    public synchronized void addPlayer(Player player){
        if (status == GameStatus.FINISHED) {
            throw new IllegalStateException("Players cannot join a finished game");
        }
        if (players.stream().anyMatch(p -> p.getId().equals(player.getId()))){
            return;
        }
        if (status == GameStatus.IN_PROGRESS && (settings == null || !settings.isLetPlayersJoinMidgame())) throw new IllegalStateException("Players cannot join after the game has started.");
        String normalizedName = player.getName().trim();

        if (players.stream().anyMatch(p -> p.getName().trim().equalsIgnoreCase(normalizedName))) {
            throw new IllegalArgumentException("Someone in that room already uses this name.");
        }
        int limit = (settings == null) ? GameSettings.DEFAULT_PLAYER_LIMIT : settings.getPlayerLimit(); //use default if null settings
        if (players.size() >= limit) throw new IllegalStateException("That room is full.");
        players.add(player);
    }
    /** Checks that a player can use the selected power-up in the current game. */
    public void validatePowerupUse(PlayerId playerId, Powerup powerup) {
        if (status != GameStatus.IN_PROGRESS) {
            throw new IllegalStateException("Powerups can only be used during an in-progress game");
        }

        if (getPlayer(playerId) == null) {
            throw new IllegalArgumentException("Player not found");
        }

        validatePowerupAllowed(getPlayer(playerId).getTeamId(), powerup);
    }
    /** Removes a non-host player from the room. */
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
    public synchronized void transferHost(PlayerId senderId, PlayerId targetId) {
        if (!host.getId().equals(senderId)) throw new IllegalArgumentException("Only the host can transfer host permissions");
        Player target = getPlayer(targetId);
        if (target == null) throw new IllegalArgumentException("Target player is not a room member");
        host = target;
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
    private static GameStatus requireStatus(GameStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Game status is required");
        }
        return status;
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
