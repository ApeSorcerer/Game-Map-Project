package com.softwareProject.game_map.domain.model;

public class Team {
    private long id;
    private String name;

    public Team(long id, String name){
        if (id <= 0){
            throw new IllegalArgumentException("Team ID must be positive");
        }
        if (name == null){
            throw new IllegalArgumentException("Team name is required");
        }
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

