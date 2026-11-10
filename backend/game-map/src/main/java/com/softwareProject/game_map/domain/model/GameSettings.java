package com.softwareProject.game_map.domain.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.softwareProject.game_map.domain.model.storm.BoundaryGeometry;
import com.softwareProject.game_map.domain.model.storm.StormPace;
import com.softwareProject.game_map.domain.model.storm.StormRadii;
import java.util.HashMap;
import java.util.Map;

public class GameSettings {

    // ------ constant config limits --------
    public static final double MAX_LOCATION_ACCURACY = 500;
    public static final double MIN_LOCATION_ACCURACY = 1;
    public static final int MIN_PLAYERS = 1;
    public static final int MAX_PLAYERS = 50;
    public static final int DEFAULT_PLAYER_LIMIT = 10;
    public static final int MAX_STORM_PHASES = 8;
    public static final double MIN_STORM_FINAL_RADIUS = 30; // below this, GPS error makes the zone unfair
    // ----------------------------------
    private LocationVisibility locationVisibility;


    private GameBoundary boundary;
    private LocationAccuracy locationAccuracy = new LocationAccuracy(100);
    
    private int playerLimit = 10;
    private boolean playersChooseTeams = true;
    private int teamSize;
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
    //------ storm -----------------------
    private boolean stormEnabled = false;
    private int stormPhases = 4; // number of shrinks
    private StormPace stormPace = StormPace.NORMAL; // the storm's timings
    private double stormFinalRadiusMeters = 75;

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
        this.stormPhases = other.stormPhases;
        this.stormPace = other.stormPace;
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
    public Map<Long, TeamPowerupSettings> getTeamPowerupSettings() {
        Map<Long, TeamPowerupSettings> copy = new HashMap<>();
        teamPowerupSettings.forEach((teamId, config) -> copy.put(teamId, new TeamPowerupSettings(config)));
        return Map.copyOf(copy);
    }
    public void setTeamPowerupSettings(Map<Long, TeamPowerupSettings> settings) {
        this.teamPowerupSettings = new HashMap<>();
        if (settings != null) settings.forEach((teamId, config) -> {
            if (teamId == null || teamId <= 0 || config == null) {
                throw new IllegalArgumentException("Team powerup settings need a positive team ID and configuration");
            }
            this.teamPowerupSettings.put(teamId, new TeamPowerupSettings(config));
        });
    }
    public boolean isPowerupAllowedForTeam(TeamId teamId, Powerup powerup) {
        if (!allowPowerups || !Boolean.TRUE.equals(powerupsAllowed.get(powerup))) return false;
        if (teamId == null || !teamId.isAssigned()) return true;
        TeamPowerupSettings teamSettings = teamPowerupSettings.get(teamId.value());
        if (teamSettings == null) return true;
        Boolean teamOverride = teamSettings.getAllowedPowerups().get(powerup);
        return teamOverride == null || teamOverride;
    }
    public int getUavDurationForTeam(TeamId teamId) {
        TeamPowerupSettings config = teamId == null ? null : teamPowerupSettings.get(teamId.value());
        return config == null ? UAV_duration_seconds : config.getUAV_duration_seconds();
    }
    public int getUavCooldownForTeam(TeamId teamId) {
        TeamPowerupSettings config = teamId == null ? null : teamPowerupSettings.get(teamId.value());
        return config == null ? UAV_cooldown_seconds : config.getUAV_cooldown_seconds();
    }
    public int getSeekAndDestroyDurationForTeam(TeamId teamId) {
        TeamPowerupSettings config = teamId == null ? null : teamPowerupSettings.get(teamId.value());
        return config == null ? SeekAndDestroy_duration_seconds : config.getSeekAndDestroy_duration_seconds();
    }
    public int getSeekAndDestroyCooldownForTeam(TeamId teamId) {
        TeamPowerupSettings config = teamId == null ? null : teamPowerupSettings.get(teamId.value());
        return config == null ? SeekAndDestroy_cooldown_seconds : config.getSeekAndDestroy_cooldown_seconds();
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
        if (stormEnabled) validateStorm();
    }

    // runs after the boundary has passed BoundaryValidator
    private void validateStorm() {
        if (boundary == null) {
            throw new IllegalArgumentException("Storm mode needs a play area. Draw one first.");
        }
        if (stormPhases < 1 || stormPhases > MAX_STORM_PHASES) {
            throw new IllegalArgumentException("The storm must shrink from 1 to " + MAX_STORM_PHASES + " times");
        }
        int maxFinal = StormRadii.largestFinalRadius(BoundaryGeometry.of(boundary));
        if (maxFinal < MIN_STORM_FINAL_RADIUS) {
            throw new IllegalArgumentException("The play area is too narrow for a storm. Make it wider.");
        }
        if (!Double.isFinite(stormFinalRadiusMeters) || stormFinalRadiusMeters < MIN_STORM_FINAL_RADIUS
                || stormFinalRadiusMeters > maxFinal) {
            throw new IllegalArgumentException("The final storm circle radius must be from " + (int) MIN_STORM_FINAL_RADIUS
                    + " to " + maxFinal + " metres for this play area");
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
    public int getStormPhases() { return stormPhases; }
    public void setStormPhases(int stormPhases) { this.stormPhases = stormPhases; }
    public StormPace getStormPace() { return stormPace; }
    // null (e.g. "stormPace": null in JSON) means the default
    public void setStormPace(StormPace stormPace) { this.stormPace = stormPace == null ? StormPace.NORMAL : stormPace; }
    public double getStormFinalRadiusMeters() { return stormFinalRadiusMeters; }
    public void setStormFinalRadiusMeters(double meters) { this.stormFinalRadiusMeters = meters; }
}
