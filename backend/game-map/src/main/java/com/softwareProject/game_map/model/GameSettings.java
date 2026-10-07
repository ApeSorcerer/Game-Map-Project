package com.softwareProject.game_map.model;

public class GameSettings {

    private LocationVisibility locationVisibility;
    private double locationAccuracy;
    //private GameBoundary boundary;
    private int playerLimit = 10;
    private boolean playersChooseTeams;
    private int teamSize;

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
}
