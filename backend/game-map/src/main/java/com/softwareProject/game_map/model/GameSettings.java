package com.softwareProject.game_map.model;

public class GameSettings {

    private LocationVisibility locationVisibility;
    private GameBoundary boundary;
    private double locationAccuracy;
    private int playerLimit = 10;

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
}
