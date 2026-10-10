package com.softwareProject.game_map.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.Instant;

public class Player {
    long id;
    String name;
    PlayerRole role;
    long teamId;
    
    // ---- power up variables -------
    private Instant uavCooldownExpiresAt;
    private Instant uavExpiresAt;
    private boolean isUavActive = false;
    private int uavActivationId = 0;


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
    public void setName(String name) {
        this.name = name;
    }
    public long getTeamId(){
        return teamId;
    }
    public void setTeamId(long teamId){
        this.teamId = teamId;
    }

    // ---- power up methods
    public synchronized boolean isUavReady() {
        return uavCooldownExpiresAt == null
                || !Instant.now().isBefore(uavCooldownExpiresAt);
    }
    public synchronized boolean isUavActive() {
        return isUavActive && uavExpiresAt != null && Instant.now().isBefore(uavExpiresAt);
    }
    public synchronized int useUav(int duration, int cooldown) {
        if (!isUavReady() || isUavActive) {
            return -1;
        }

        Instant now = Instant.now();

        uavExpiresAt = now.plusSeconds(duration);
        uavCooldownExpiresAt = uavExpiresAt.plusSeconds(cooldown);

        isUavActive = true;
        return ++uavActivationId; //TODO Maybe change
    }
    public synchronized boolean deactivateUav(long activationId) {
        if (!isUavActive || activationId != uavActivationId) {
            return false;
        }

        isUavActive = false;
        return true;
    }
}
