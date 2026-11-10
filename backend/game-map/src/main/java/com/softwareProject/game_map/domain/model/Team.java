package com.softwareProject.game_map.domain.model;

public class Team {
    private final TeamId id;
    private String name;

    public Team(TeamId id, String name){
        if (id == null || !id.isAssigned()){
            throw new IllegalArgumentException("Team ID must be positive");
        }
        if (name == null){
            throw new IllegalArgumentException("Team name is required");
        }
        this.id = id;
        this.name = name;
    }
    public TeamId getId(){
        return id;
    }
    public String getName() {
        return name;
    }
}

