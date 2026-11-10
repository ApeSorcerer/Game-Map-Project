package com.softwareProject.game_map.domain.model;

public class PlayerLocationData{
    private PlayerId playerId;
    private double lat;
    private double lng;
    private double accuracy;
    private boolean approximate; //whether or not vicinity is selected visibility
    private boolean inStorm; //caught by the storm, so revealed exactly to everyone

    public PlayerId getPlayerId() {
        return playerId;
    }
    public void setPlayerId(PlayerId playerId) {
        this.playerId = playerId;
    }
    public double getLat() {
        return lat;
    }
    public void setLat(double lat) {
        this.lat = lat;
    }
    public double getLng() {
        return lng;
    }
    public void setLng(double lng) {
        this.lng = lng;
    }
    public double getAccuracy() {
        return accuracy;
    }
    public void setAccuracy(double accuracy) {
        this.accuracy = accuracy;
    }
    public boolean getApproximate() {
        return approximate;
    }
    public void setApproximate(boolean approximate) {
        this.approximate = approximate;
    }
    public boolean getInStorm() {
        return inStorm;
    }
    public void setInStorm(boolean inStorm) {
        this.inStorm = inStorm;
    }
}
