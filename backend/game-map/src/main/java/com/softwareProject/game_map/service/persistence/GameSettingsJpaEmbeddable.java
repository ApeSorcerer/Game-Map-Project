package com.softwareProject.game_map.service.persistence;

import com.softwareProject.game_map.model.LocationVisibility;
import com.softwareProject.game_map.model.Powerup;
import jakarta.persistence.*;
import java.util.HashMap;
import java.util.Map;

@Embeddable
public class GameSettingsJpaEmbeddable {
    @Enumerated(EnumType.STRING) private LocationVisibility locationVisibility;
    private double locationAccuracy;
    private int playerLimit;
    private boolean playersChooseTeams;
    private int teamSize;
    private boolean letPlayersJoinMidgame;
    private boolean allowPowerups;
    private int uavCooldownSeconds;
    private int uavDurationSeconds;
    private int uavRadiusMeters;
    // JSON of the GameBoundary (type CIRCLE or POLYGON), null when no play area is drawn
    @Column(columnDefinition = "text") private String boundaryJson;
    // wrapper types: ddl-auto adds these as nullable columns, so rows from before storm mode hold nulls
    private Boolean stormEnabled;
    private Integer stormPhases;
    private Integer stormGraceSeconds;
    private Integer stormHoldSeconds;
    private Integer stormShrinkSeconds;
    private Integer stormMovePauseSeconds;
    private Double stormSpeedMps;
    private Double stormFinalRadiusMeters;

    @ElementCollection
    @CollectionTable(name = "room_allowed_powerups", joinColumns = @JoinColumn(name = "room_id"))
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "powerup")
    @Column(name = "allowed", nullable = false)
    private Map<Powerup, Boolean> powerupsAllowed = new HashMap<>();

    protected GameSettingsJpaEmbeddable() {}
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
    public int getUavCooldownSeconds() { return uavCooldownSeconds; }
    public void setUavCooldownSeconds(int v) { uavCooldownSeconds = v; }
    public int getUavDurationSeconds() { return uavDurationSeconds; }
    public void setUavDurationSeconds(int v) { uavDurationSeconds = v; }
    public int getUavRadiusMeters() { return uavRadiusMeters; }
    public void setUavRadiusMeters(int v) { uavRadiusMeters = v; }
    public String getBoundaryJson() { return boundaryJson; }
    public void setBoundaryJson(String v) { boundaryJson = v; }
    public Boolean getStormEnabled() { return stormEnabled; }
    public void setStormEnabled(Boolean v) { stormEnabled = v; }
    public Integer getStormPhases() { return stormPhases; }
    public void setStormPhases(Integer v) { stormPhases = v; }
    public Integer getStormGraceSeconds() { return stormGraceSeconds; }
    public void setStormGraceSeconds(Integer v) { stormGraceSeconds = v; }
    public Integer getStormHoldSeconds() { return stormHoldSeconds; }
    public void setStormHoldSeconds(Integer v) { stormHoldSeconds = v; }
    public Integer getStormShrinkSeconds() { return stormShrinkSeconds; }
    public void setStormShrinkSeconds(Integer v) { stormShrinkSeconds = v; }
    public Integer getStormMovePauseSeconds() { return stormMovePauseSeconds; }
    public void setStormMovePauseSeconds(Integer v) { stormMovePauseSeconds = v; }
    public Double getStormSpeedMps() { return stormSpeedMps; }
    public void setStormSpeedMps(Double v) { stormSpeedMps = v; }
    public Double getStormFinalRadiusMeters() { return stormFinalRadiusMeters; }
    public void setStormFinalRadiusMeters(Double v) { stormFinalRadiusMeters = v; }
    public Map<Powerup, Boolean> getPowerupsAllowed() { return powerupsAllowed; }
    public void setPowerupsAllowed(Map<Powerup, Boolean> v) { powerupsAllowed = v == null ? new HashMap<>() : new HashMap<>(v); }
}
