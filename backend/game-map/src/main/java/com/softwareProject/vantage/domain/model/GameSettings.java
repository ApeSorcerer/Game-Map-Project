package com.softwareProject.vantage.domain.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.softwareProject.vantage.domain.model.storm.StormPace;
import com.softwareProject.vantage.domain.model.storm.StormPlan;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

/**
 * Stores configurable rules for game
 * <p>
 *     Includes player limits, team settings, location visibility, game boundaries and powerup configuration
 *     Provides validation to ensure settings meet the game's constraints
 * </p>
 */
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
    private int SeekAndDestroy_cooldown_seconds = 300;
    private int SeekAndDestroy_duration_seconds = 30;
    private Map<Long, TeamPowerupSettings> teamPowerupSettings = new HashMap<>();
    //------ storm -------------------
    /** Whether the storm is on. Needs a circle boundary. */
    private boolean stormEnabled = false;
    /** How fast the storm shrinks. */
    private StormPace stormPace = StormPace.NORMAL;
    /** Number of shrinks (1-8). */
    private int stormPhases = 4;
    /** Final zone radius in metres (50-1000). */
    private double stormFinalRadiusMeters = 50;

    public GameSettings(){}

    /**
     * Creates a copy of an existing game configuration
     * @param other settings to copy
     * @throws IllegalArgumentException if other is null
     */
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
        this.SeekAndDestroy_cooldown_seconds = other.SeekAndDestroy_cooldown_seconds;
        this.SeekAndDestroy_duration_seconds = other.SeekAndDestroy_duration_seconds;
        this.teamPowerupSettings = new HashMap<>();
        other.teamPowerupSettings.forEach((teamId, config) ->
                this.teamPowerupSettings.put(teamId, new TeamPowerupSettings(config)));
        this.stormEnabled = other.stormEnabled;
        this.stormPace = other.stormPace;
        this.stormPhases = other.stormPhases;
        this.stormFinalRadiusMeters = other.stormFinalRadiusMeters;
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
    public Map<Long, Set<Long>> getTeamVisibility() { return copyTeamVisibility(teamVisibility); }
    public void setTeamVisibility(Map<Long, Set<Long>> visibility) { this.teamVisibility = copyTeamVisibility(visibility); }
    private static Map<Long, Set<Long>> copyTeamVisibility(Map<Long, Set<Long>> source) {
        Map<Long, Set<Long>> copy = new HashMap<>();
        if (source != null) source.forEach((team, visibleTeams) ->
                copy.put(team, visibleTeams == null ? new HashSet<>() : new HashSet<>(visibleTeams)));
        return copy;
    }
    public boolean isLetPlayersJoinMidgame() { return letPlayersJoinMidgame; }
    public void setLetPlayersJoinMidgame(boolean letPlayersJoinMidgame) { this.letPlayersJoinMidgame = letPlayersJoinMidgame; }
    /** Sets whether power-ups are enabled for the game. */
    public void setAllowPowerups(boolean allowPowerups){
        this.allowPowerups = allowPowerups;
    }
    /** Returns whether power-ups are enabled for the game. */
    public boolean isAllowPowerups() { return allowPowerups; }
    /** Returns whether power-ups are enabled for the game. */
    public boolean arePowerupsAllowed() {
        return allowPowerups;
    }
    /** Returns which power-up types are enabled for the game. */
    public Map<Powerup, Boolean> getAllowedPowerups() {
        return Map.copyOf(powerupsAllowed);
    }
    /** Sets which power-up types are enabled for the game. */
    public void setAllowedPowerups(Map<Powerup, Boolean> powerupsAllowed) {
        this.powerupsAllowed = powerupsAllowed == null ? new HashMap<>() : new HashMap<>(powerupsAllowed);
    }
    /** Returns a copy of the per-team power-up settings. */
    public Map<Long, TeamPowerupSettings> getTeamPowerupSettings() {
        Map<Long, TeamPowerupSettings> copy = new HashMap<>();
        teamPowerupSettings.forEach((teamId, config) -> copy.put(teamId, new TeamPowerupSettings(config)));
        return Map.copyOf(copy);
    }
    /** Replaces the per-team power-up settings. */
    public void setTeamPowerupSettings(Map<Long, TeamPowerupSettings> settings) {
        this.teamPowerupSettings = new HashMap<>();
        if (settings != null) settings.forEach((teamId, config) -> {
            if (teamId == null || teamId <= 0 || config == null) {
                throw new IllegalArgumentException("Team powerup settings need a positive team ID and configuration");
            }
            this.teamPowerupSettings.put(teamId, new TeamPowerupSettings(config));
        });
    }
    /** Returns whether the given power-up is enabled for a team. */
    public boolean isPowerupAllowedForTeam(TeamId teamId, Powerup powerup) {
        if (!allowPowerups || !Boolean.TRUE.equals(powerupsAllowed.get(powerup))) return false;
        if (teamId == null || !teamId.isAssigned()) return true;
        TeamPowerupSettings teamSettings = teamPowerupSettings.get(teamId.value());
        if (teamSettings == null) return true;
        Boolean teamOverride = teamSettings.getAllowedPowerups().get(powerup);
        return teamOverride == null || teamOverride;
    }
    /** Returns the UAV duration configured for a team, or the game default. */
    public int getUavDurationForTeam(TeamId teamId) {
        TeamPowerupSettings config = teamId == null ? null : teamPowerupSettings.get(teamId.value());
        return config == null ? UAV_duration_seconds : config.getUAV_duration_seconds();
    }
    /** Returns the UAV cooldown configured for a team, or the game default. */
    public int getUavCooldownForTeam(TeamId teamId) {
        TeamPowerupSettings config = teamId == null ? null : teamPowerupSettings.get(teamId.value());
        return config == null ? UAV_cooldown_seconds : config.getUAV_cooldown_seconds();
    }
    /** Returns the Seek and Destroy duration configured for a team, or the game default. */
    public int getSeekAndDestroyDurationForTeam(TeamId teamId) {
        TeamPowerupSettings config = teamId == null ? null : teamPowerupSettings.get(teamId.value());
        return config == null ? SeekAndDestroy_duration_seconds : config.getSeekAndDestroy_duration_seconds();
    }
    /** Returns the Seek and Destroy cooldown configured for a team, or the game default. */
    public int getSeekAndDestroyCooldownForTeam(TeamId teamId) {
        TeamPowerupSettings config = teamId == null ? null : teamPowerupSettings.get(teamId.value());
        return config == null ? SeekAndDestroy_cooldown_seconds : config.getSeekAndDestroy_cooldown_seconds();
    }

    /**
     * Validates current game configuration
     * <p>
     *     Checks game boundaries, player and team limits, location visibility and team-specific settings
     * </p>
     */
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
        if (UAV_cooldown_seconds < 0  || UAV_duration_seconds < 1) {
            throw new IllegalArgumentException(
                    "UAV settings must use a positive duration and a non-negative cooldown"
            );
        }
        if (SeekAndDestroy_cooldown_seconds < 0 || SeekAndDestroy_duration_seconds < 1) {
            throw new IllegalArgumentException("Seek and Destroy settings must use a positive duration and a non-negative cooldown");
        }
        teamPowerupSettings.values().forEach(TeamPowerupSettings::validate);
        if (locationVisibility == LocationVisibility.VICINITY && (locationAccuracy.meters() < MIN_LOCATION_ACCURACY
                || locationAccuracy.meters() > MAX_LOCATION_ACCURACY)) {
            throw new IllegalArgumentException(
                    "Vicinity accuracy must be from " + MIN_LOCATION_ACCURACY
                            + " to " + MAX_LOCATION_ACCURACY + " metres"
            );
        }
        if (stormEnabled) {
            if (!(boundary instanceof CircleBoundary)) throw new IllegalArgumentException("The storm needs a circle play area.");
            if (stormPace == null) throw new IllegalArgumentException("Pick how fast the storm shrinks.");
            if (stormPhases < 1 || stormPhases > 8) throw new IllegalArgumentException("The storm must shrink 1 to 8 times.");
            if (!(stormFinalRadiusMeters >= StormPlan.MIN_RADIUS_METERS && stormFinalRadiusMeters <= 1000)) {
                throw new IllegalArgumentException("The final zone must be 50 to 1000 metres.");
            }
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
    @JsonProperty("SeekAndDestroy_cooldown_seconds")
    public int getSeekAndDestroy_cooldown_seconds() { return SeekAndDestroy_cooldown_seconds; }
    @JsonProperty("SeekAndDestroy_cooldown_seconds")
    public void setSeekAndDestroy_cooldown_seconds(int seconds) { this.SeekAndDestroy_cooldown_seconds = seconds; }
    @JsonProperty("SeekAndDestroy_duration_seconds")
    public int getSeekAndDestroy_duration_seconds() { return SeekAndDestroy_duration_seconds; }
    @JsonProperty("SeekAndDestroy_duration_seconds")
    public void setSeekAndDestroy_duration_seconds(int seconds) { this.SeekAndDestroy_duration_seconds = seconds; }

    // ---- storm
    public boolean isStormEnabled() { return stormEnabled; }
    public void setStormEnabled(boolean stormEnabled) { this.stormEnabled = stormEnabled; }
    public StormPace getStormPace() { return stormPace; }
    public void setStormPace(StormPace stormPace) { this.stormPace = stormPace; }
    public int getStormPhases() { return stormPhases; }
    public void setStormPhases(int stormPhases) { this.stormPhases = stormPhases; }
    public double getStormFinalRadiusMeters() { return stormFinalRadiusMeters; }
    public void setStormFinalRadiusMeters(double stormFinalRadiusMeters) { this.stormFinalRadiusMeters = stormFinalRadiusMeters; }
}
