package com.softwareProject.game_map.model;

import com.softwareProject.game_map.model.storm.BoundaryGeometry;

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
    // the first circle is 0.9 x the largest circle that fits, so the final one can be at most that
    public static final double STORM_FIRST_CIRCLE_FRACTION = 0.9;
    // ----------------------------------
    private LocationVisibility locationVisibility;


    private GameBoundary boundary;
    private double locationAccuracy = 100;
    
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
    private int UAV_radius_meters = 250;
    //------ storm -----------------------
    private boolean stormEnabled = false;
    private int stormPhases = 4; // number of shrinks
    private int stormGraceSeconds = 300; // before the first shrink
    private int stormHoldSeconds = 180; // wait between shrinks, next circle shown
    private int stormShrinkSeconds = 120; // minimum length of each shrink
    private int stormMovePauseSeconds = 120; // pause between moves of the final zone
    private double stormSpeedMps = 1.0; // fastest the wall moves, and the final zone's speed
    private double stormFinalRadiusMeters = 75;

    public GameSettings(){}
    public GameSettings(GameSettings other){
        if (other == null){
            throw new IllegalArgumentException("Settings cannot be null");
        }
        this.locationVisibility = other.locationVisibility;
        this.locationAccuracy = other.locationAccuracy;
        this.playerLimit = other.playerLimit;
        this.playersChooseTeams = other.playersChooseTeams;
        this.teamSize = other.teamSize;
        this.letPlayersJoinMidgame = other.letPlayersJoinMidgame;
        this.allowPowerups = other.allowPowerups;
        this.powerupsAllowed = new HashMap<>(other.powerupsAllowed);
        this.UAV_cooldown_seconds = other.UAV_cooldown_seconds;
        this.UAV_duration_seconds = other.UAV_duration_seconds;
        this.UAV_radius_meters = other.UAV_radius_meters;
        this.boundary = copyBoundary(other.boundary);
        this.stormEnabled = other.stormEnabled;
        this.stormPhases = other.stormPhases;
        this.stormGraceSeconds = other.stormGraceSeconds;
        this.stormHoldSeconds = other.stormHoldSeconds;
        this.stormShrinkSeconds = other.stormShrinkSeconds;
        this.stormMovePauseSeconds = other.stormMovePauseSeconds;
        this.stormSpeedMps = other.stormSpeedMps;
        this.stormFinalRadiusMeters = other.stormFinalRadiusMeters;
    }

    // deep copy, so a caller holding the copy can't change the room's boundary
    private static GameBoundary copyBoundary(GameBoundary boundary) {
        if (boundary instanceof CircleBoundary c) {
            CircleBoundary copy = new CircleBoundary();
            copy.setCenter(c.getCenter() == null ? null : new GeoPoint(c.getCenter().getLat(), c.getCenter().getLng()));
            copy.setRadiusMeters(c.getRadiusMeters());
            return copy;
        }
        if (boundary instanceof PolygonBoundary p) {
            PolygonBoundary copy = new PolygonBoundary();
            copy.setPoints(p.getPoints() == null ? null
                    : p.getPoints().stream().map(pt -> pt == null ? null : new GeoPoint(pt.getLat(), pt.getLng())).toList());
            return copy;
        }
        return boundary;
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
        this.boundary = boundary;
    }
    
    public double getLocationAccuracy() {
        return locationAccuracy;
    }
    public void setLocationAccuracy(double locationAccuracy) {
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
    public HashMap<Powerup, Boolean>  getAllowedPowerups() {
        return powerupsAllowed;
    }
    public void setAllowedPowerups(Map<Powerup, Boolean> powerupsAllowed) {
        this.powerupsAllowed = powerupsAllowed == null ? new HashMap<>() : new HashMap<>(powerupsAllowed);
    }
    public void validate(){
        if (playerLimit < MIN_PLAYERS  || playerLimit > MAX_PLAYERS){
            throw new IllegalArgumentException("Player limit must be from " + MIN_PLAYERS + " to" + MAX_PLAYERS);
        }
        if (locationVisibility == null){
            throw new IllegalArgumentException("Location visibility is required");
        }
        if (teamSize < 0  || teamSize > MAX_PLAYERS){
            throw new IllegalArgumentException("Team size must be from 0 to " + MAX_PLAYERS);
        }
        if (UAV_cooldown_seconds < 0  || UAV_duration_seconds < 1  || UAV_radius_meters < 1) {
            throw new IllegalArgumentException(
                    "UAV settings must use positive duration and radius, and a non-negative cooldown"
            );
        }
        if (locationVisibility == LocationVisibility.VICINITY && (!Double.isFinite(locationAccuracy)  || locationAccuracy < MIN_LOCATION_ACCURACY
                || locationAccuracy > MAX_LOCATION_ACCURACY)) {
            throw new IllegalArgumentException(
                    "Vicinity accuracy must be from " + MIN_LOCATION_ACCURACY
                            + " to " + MAX_LOCATION_ACCURACY + " metres"
            );
        }
        if (stormEnabled) validateStorm();
    }

    // assumes the boundary itself has already passed BoundaryValidator
    private void validateStorm() {
        if (boundary == null) {
            throw new IllegalArgumentException("Storm mode needs a play area. Draw one first.");
        }
        if (stormPhases < 1 || stormPhases > MAX_STORM_PHASES) {
            throw new IllegalArgumentException("The storm must shrink from 1 to " + MAX_STORM_PHASES + " times");
        }
        if (stormGraceSeconds < 0 || stormGraceSeconds > 3600) {
            throw new IllegalArgumentException("The storm must start within an hour");
        }
        if (outside(stormHoldSeconds, 5, 1800) || outside(stormShrinkSeconds, 5, 1800) || outside(stormMovePauseSeconds, 5, 1800)) {
            throw new IllegalArgumentException("Storm hold, shrink and pause times must be from 5 to 1800 seconds");
        }
        if (!Double.isFinite(stormSpeedMps) || stormSpeedMps < 0.3 || stormSpeedMps > 50) {
            throw new IllegalArgumentException("Storm speed must be from 0.3 to 50 metres per second");
        }
        double maxFinal = Math.floor(STORM_FIRST_CIRCLE_FRACTION * BoundaryGeometry.of(boundary).inscribedRadius());
        if (maxFinal < MIN_STORM_FINAL_RADIUS) {
            throw new IllegalArgumentException("The play area is too narrow for a storm. Make it wider.");
        }
        if (!Double.isFinite(stormFinalRadiusMeters) || stormFinalRadiusMeters < MIN_STORM_FINAL_RADIUS
                || stormFinalRadiusMeters > maxFinal) {
            throw new IllegalArgumentException("The final storm circle radius must be from " + (int) MIN_STORM_FINAL_RADIUS
                    + " to " + (int) maxFinal + " metres for this play area");
        }
    }

    private static boolean outside(int value, int min, int max) {
        return value < min || value > max;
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

    // ---- storm
    public boolean isStormEnabled() { return stormEnabled; }
    public void setStormEnabled(boolean stormEnabled) { this.stormEnabled = stormEnabled; }
    public int getStormPhases() { return stormPhases; }
    public void setStormPhases(int stormPhases) { this.stormPhases = stormPhases; }
    public int getStormGraceSeconds() { return stormGraceSeconds; }
    public void setStormGraceSeconds(int seconds) { this.stormGraceSeconds = seconds; }
    public int getStormHoldSeconds() { return stormHoldSeconds; }
    public void setStormHoldSeconds(int seconds) { this.stormHoldSeconds = seconds; }
    public int getStormShrinkSeconds() { return stormShrinkSeconds; }
    public void setStormShrinkSeconds(int seconds) { this.stormShrinkSeconds = seconds; }
    public int getStormMovePauseSeconds() { return stormMovePauseSeconds; }
    public void setStormMovePauseSeconds(int seconds) { this.stormMovePauseSeconds = seconds; }
    public double getStormSpeedMps() { return stormSpeedMps; }
    public void setStormSpeedMps(double stormSpeedMps) { this.stormSpeedMps = stormSpeedMps; }
    public double getStormFinalRadiusMeters() { return stormFinalRadiusMeters; }
    public void setStormFinalRadiusMeters(double meters) { this.stormFinalRadiusMeters = meters; }
}
