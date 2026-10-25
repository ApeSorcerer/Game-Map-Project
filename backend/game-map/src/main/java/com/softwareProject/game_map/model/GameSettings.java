package com.softwareProject.game_map.model;

import java.util.HashMap;
import java.util.Map;

public class GameSettings {

    // ------ constant config limits --------
    public static final double MAX_LOCATION_ACCURACY = 500;
    public static final double MIN_LOCATION_ACCURACY = 1;
    public static final int MIN_PLAYERS = 1;
    public static final int MAX_PLAYERS = 50;
    public static final int DEFAULT_PLAYER_LIMIT = 10;
    // ----------------------------------
    private LocationVisibility locationVisibility;
    private double locationAccuracy = 100;
    //private GameBoundary boundary;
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
