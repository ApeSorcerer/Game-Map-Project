package com.softwareProject.game_map.domain.model;

public class Player {
    private long id;
    private String name;
    private PlayerRole role;
    private long teamId;


    public Player(long id, String name) {
        this.id = id;
        this.name = name;
    }

    public long getId() {
        return id;
    }
    public void setId(long id) {
        this.id = id;
    }
    public String getName() {
        return name;
    }
    public PlayerRole getRole() {
        return role;
    }

    /*
    public void setRole(PlayerRole role) {
        this.role = role;
    }
    public void setName(String name) {
        this.name = name;
    }
    public long getTeamId(){
        return teamId;
    }
    void assignToTeam(long teamId){
        this.teamId = teamId;
    }
    public void restoreTeamId(long teamId) {
        this.teamId = teamId;
    }
    */

    public void validate(){
        if (name == null || name.trim().isBlank() || name.trim().length() > 24){
            throw new IllegalArgumentException("Username must be 1 to 24 characters");
        }
    }

}
