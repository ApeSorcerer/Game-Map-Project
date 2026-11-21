package com.softwareProject.game_map.domain.model;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

public class GameSettings {

    // ------ constant config limits --------
    public static final double MAX_LOCATION_ACCURACY = 500;
    public static final double MIN_LOCATION_ACCURACY = 1;
    public static final int MIN_PLAYERS = 1;
    public static final int MAX_PLAYERS = 50;
    public static final int DEFAULT_PLAYER_LIMIT = 10;
    // ----------------------------------
    private LocationVisibility locationVisibility;


    private GameBoundary boundary;
    private LocationAccuracy locationAccuracy = new LocationAccuracy(100);
    
    private int playerLimit = 10;
    private boolean playersChooseTeams = true;
    private int teamSize;
    private boolean teamVisibilityCustomized;
    /** Additional teams each team may see when location visibility is TEAM_ONLY. */
    private Map<Long, Set<Long>> teamVisibility = new HashMap<>();
    private boolean letPlayersJoinMidgame;
    //------ power ups -------------------
    private boolean allowPowerups = false; // authoratative yes or no for any power ups
    private HashMap<Powerup, Boolean> powerupsAllowed = new HashMap<>(Map.of(
            Powerup.UAV, Boolean.FALSE,
            Powerup.SeekAndDestroy, Boolean.FALSE,
            Powerup.StormBomb, Boolean.FALSE,
            Powerup.Lie, Boolean.FALSE
    ));//specific powerups that are or aren't allowed

    int UAV_cooldown_seconds = 300; //5 min
    private int UAV_duration_seconds = 30;
    private int UAV_radius_meters = 250;

    public GameSettings(){}
    public GameSettings(GameSettings other){
        if (other == null){
            throw new IllegalArgumentException("Settings cannot be null");
        }
        this.locationVisibility = other.locationVisibility;
        // Boundaries are immutable value objects, so sharing this reference is safe.
        this.boundary = other.boundary;
        this.locationAccuracy = other.locationAccuracy;
        this.playerLimit = other.playerLimit;
        this.playersChooseTeams = other.playersChooseTeams;
        this.teamSize = other.teamSize;
        this.teamVisibilityCustomized = other.teamVisibilityCustomized;
        this.teamVisibility = copyTeamVisibility(other.teamVisibility);
        this.letPlayersJoinMidgame = other.letPlayersJoinMidgame;
        this.allowPowerups = other.allowPowerups;
        this.powerupsAllowed = new HashMap<>(other.powerupsAllowed);
        this.UAV_cooldown_seconds = other.UAV_cooldown_seconds;
        this.UAV_duration_seconds = other.UAV_duration_seconds;
        this.UAV_radius_meters = other.UAV_radius_meters;
    }

    public LocationVisibility getLocationVisibility() {
        return locationVisibility;
    }

    public void setLocationVisibility(LocationVisibility locationVisibility) {
        this.locationVisibility = locationVisibility;
    }

    public int getPlayerLimit() {
        return playerLimit;
    }

    public void setPlayerLimit(int playerLimit) {
        this.playerLimit = playerLimit;
    }

    public GameBoundary getBoundary() {
        return boundary;
    }

    public void setBoundary(GameBoundary boundary) {
        String error = BoundaryValidator.validate(boundary);
        if (error != null) throw new IllegalArgumentException(error);
        this.boundary = boundary;
    }
    
    public LocationAccuracy getLocationAccuracy() {
        return locationAccuracy;
    }
    public void setLocationAccuracy(LocationAccuracy locationAccuracy) {
        if (locationAccuracy == null) {
            throw new IllegalArgumentException("Location accuracy is required");
        }
        this.locationAccuracy = locationAccuracy;
    }
    public boolean isPlayersChooseTeams(){
        return playersChooseTeams;
    }
    public void setPlayersChooseTeams(boolean playersChooseTeams){
        this.playersChooseTeams = playersChooseTeams;
    }
    public int getTeamSize(){
        return teamSize;
    }
    public void setTeamSize(int teamSize){
        this.teamSize = teamSize;
    }
    public boolean isTeamVisibilityCustomized() { return teamVisibilityCustomized; }
    public void setTeamVisibilityCustomized(boolean customized) { this.teamVisibilityCustomized = customized; }
    public Map<Long, Set<Long>> getTeamVisibility() {
        return copyTeamVisibility(teamVisibility);
    }
    public void setTeamVisibility(Map<Long, Set<Long>> teamVisibility) {
        this.teamVisibility = copyTeamVisibility(teamVisibility);
    }
    private static Map<Long, Set<Long>> copyTeamVisibility(Map<Long, Set<Long>> source) {
        Map<Long, Set<Long>> copy = new HashMap<>();
        if (source != null) source.forEach((team, visibleTeams) ->
                copy.put(team, visibleTeams == null ? new HashSet<>() : new HashSet<>(visibleTeams)));
        return copy;
    }
    public boolean isLetPlayersJoinMidgame() { return letPlayersJoinMidgame; }
    public void setLetPlayersJoinMidgame(boolean letPlayersJoinMidgame) { this.letPlayersJoinMidgame = letPlayersJoinMidgame; }
    public void setAllowPowerups(boolean allowPowerups){
        this.allowPowerups = allowPowerups;
    }
    public boolean isAllowPowerups() { return allowPowerups; }
    public boolean arePowerupsAllowed() {
        return allowPowerups;
    }
    public Map<Powerup, Boolean> getAllowedPowerups() {
        return Map.copyOf(powerupsAllowed);
    }
    public void setAllowedPowerups(Map<Powerup, Boolean> powerupsAllowed) {
        this.powerupsAllowed = powerupsAllowed == null ? new HashMap<>() : new HashMap<>(powerupsAllowed);
    }
    public void validate(){
        String boundaryError = BoundaryValidator.validate(boundary);
        if (boundaryError != null) throw new IllegalArgumentException(boundaryError);
        if (playerLimit < MIN_PLAYERS  || playerLimit > MAX_PLAYERS){
            throw new IllegalArgumentException("Player limit must be from " + MIN_PLAYERS + " to" + MAX_PLAYERS);
        }
        if (locationVisibility == null){
            throw new IllegalArgumentException("Location visibility is required");
        }
        if (teamSize < 0  || teamSize > MAX_PLAYERS){
            throw new IllegalArgumentException("Team size must be from 0 to " + MAX_PLAYERS);
        }
        for (Map.Entry<Long, Set<Long>> entry : teamVisibility.entrySet()) {
            if (entry.getKey() == null || entry.getKey() <= 0 || entry.getValue() == null
                    || entry.getValue().stream().anyMatch(id -> id == null || id <= 0)) {
                throw new IllegalArgumentException("Team visibility must use positive team IDs");
            }
        }
        if (UAV_cooldown_seconds < 0  || UAV_duration_seconds < 1  || UAV_radius_meters < 1) {
            throw new IllegalArgumentException(
                    "UAV settings must use positive duration and radius, and a non-negative cooldown"
            );
        }
        if (locationVisibility == LocationVisibility.VICINITY && (locationAccuracy.meters() < MIN_LOCATION_ACCURACY
                || locationAccuracy.meters() > MAX_LOCATION_ACCURACY)) {
            throw new IllegalArgumentException(
                    "Vicinity accuracy must be from " + MIN_LOCATION_ACCURACY
                            + " to " + MAX_LOCATION_ACCURACY + " metres"
            );
        }
    }


    // ---- powerups
    public int getUAV_cooldown_seconds() {
        return UAV_cooldown_seconds;
    }
    public void setUAV_cooldown_seconds(int seconds) { this.UAV_cooldown_seconds = seconds; }
    public int getUAV_duration_seconds() {
        return UAV_duration_seconds;
    }
    public void setUAV_duration_seconds(int seconds) { this.UAV_duration_seconds = seconds; }
    public int getUAV_radius_meters() {
        return UAV_radius_meters;
    }
    public void setUAV_radius_meters(int meters) { this.UAV_radius_meters = meters; }
}
