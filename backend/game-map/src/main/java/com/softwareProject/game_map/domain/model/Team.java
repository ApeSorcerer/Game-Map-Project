package com.softwareProject.game_map.domain.model;

/**
 * Represents team within a multiplayer game room
 * Each team has a unique ID and a name
 */
public class Team {
    private final TeamId id;
    private String name;

    /**
     * Creates team with given ID and Name
     * @param id unique team identifier
     * @param name team name
     * @throws IllegalArgumentException if the ID is not valid or name is null
     */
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

    /**
     * Returns team's unique ID
     * @return team ID
     */
    public TeamId getId(){
        return id;
    }

    /**
     * Returns team's name
     * @return team name
     */
    public String getName() {
        return name;
    }
}

