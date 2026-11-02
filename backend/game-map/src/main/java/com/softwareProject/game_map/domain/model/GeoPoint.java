package com.softwareProject.game_map.domain.model;

public class GeoPoint {
    private double lat;
    private double lng;

    //Jackson calls to get a blank object, then uses setters
    public GeoPoint(){}

    public GeoPoint(double lat, double lng) {
        this.lat = lat;
        this.lng = lng;
    }

    public double getLat() {
        return lat;
    }
    public void setLat(double lat){
        this.lat = lat;
    }
    public double getLng(){
        return lng;
    }
    public void setLng(double lng){
        this.lng = lng;
    }

    
}
