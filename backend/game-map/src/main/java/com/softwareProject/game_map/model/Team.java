package com.softwareProject.game_map.model;

public class Team {
    private long id;
    private String name;

    public Team(long id, String name){
        this.id = id;
        this.name = name;
    }
    public long getId(){
        return id;
    }
    public String getName() {
        return name;
    }
}

