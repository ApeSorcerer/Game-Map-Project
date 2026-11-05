
package com.softwareProject.game_map.service.persistence;

import java.util.HashMap;
import java.util.Map;

import com.softwareProject.game_map.model.LocationVisibility;
import com.softwareProject.game_map.model.Powerup;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;

@Embeddable
public class GamePresetJpaEmbeddable {

    @Enumerated(EnumType.STRING)
    private LocationVisibility locationVisibility;

    private double locationAccuracy;
    private int playerLimit;
    private boolean playersChooseTeams;
    private int teamSize;
    private boolean letPlayersJoinMidgame;
    private boolean allowPowerups;

    @Column(name = "boundary_json", columnDefinition = "TEXT")
    private String boundaryJson;

    private int uavCooldownSeconds;
    private int uavDurationSeconds;
    private int uavRadiusMeters;

    @ElementCollection
    @CollectionTable(
        name = "preset_allowed_powerups",
        joinColumns = @JoinColumn(name = "preset_id")
    )
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "powerup")
    @Column(name = "allowed", nullable = false)
    private Map<Powerup, Boolean> powerupsAllowed = new HashMap<>();

    protected GamePresetJpaEmbeddable() {}

    public LocationVisibility getLocationVisibility() { return locationVisibility; }
    public void setLocationVisibility(LocationVisibility v) { locationVisibility = v; }

    public double getLocationAccuracy() { return locationAccuracy; }
    public void setLocationAccuracy(double v) { locationAccuracy = v; }

    public int getPlayerLimit() { return playerLimit; }
    public void setPlayerLimit(int v) { playerLimit = v; }

    public boolean isPlayersChooseTeams() { return playersChooseTeams; }
    public void setPlayersChooseTeams(boolean v) { playersChooseTeams = v; }

    public int getTeamSize() { return teamSize; }
    public void setTeamSize(int v) { teamSize = v; }

    public boolean isLetPlayersJoinMidgame() { return letPlayersJoinMidgame; }
    public void setLetPlayersJoinMidgame(boolean v) { letPlayersJoinMidgame = v; }

    public boolean isAllowPowerups() { return allowPowerups; }
    public void setAllowPowerups(boolean v) { allowPowerups = v; }

    public String getBoundaryJson() { return boundaryJson; }
    public void setBoundaryJson(String v) { boundaryJson = v; }

    public int getUavCooldownSeconds() { return uavCooldownSeconds; }
    public void setUavCooldownSeconds(int v) { uavCooldownSeconds = v; }

    public int getUavDurationSeconds() { return uavDurationSeconds; }
    public void setUavDurationSeconds(int v) { uavDurationSeconds = v; }

    public int getUavRadiusMeters() { return uavRadiusMeters; }
    public void setUavRadiusMeters(int v) { uavRadiusMeters = v; }

    public Map<Powerup, Boolean> getPowerupsAllowed() { return powerupsAllowed; }
    public void setPowerupsAllowed(Map<Powerup, Boolean> v) {
        powerupsAllowed = v == null ? new HashMap<>() : new HashMap<>(v);
    }
}
