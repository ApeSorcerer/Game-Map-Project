package com.softwareProject.game_map.adapters.persistence.entities;

import com.softwareProject.game_map.domain.model.LocationVisibility;
import com.softwareProject.game_map.domain.model.Powerup;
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
    // Boundary stored as JSON
    @Column(name = "boundary_json", columnDefinition = "TEXT")
    private String boundaryJson;
    @Column(name = "team_powerups_json", columnDefinition = "TEXT")
    private String teamPowerupSettingsJson;
    private int uavCooldownSeconds;
    private int uavDurationSeconds;
    private Integer seekAndDestroyCooldownSeconds = 300;
    private Integer seekAndDestroyDurationSeconds = 30;
    // wrapper types: ddl-auto adds these as nullable columns, so rows from before storm mode hold nulls
    private Boolean stormEnabled;
    private Integer stormPhases;
    // StormPace name; a plain string so an unknown name in an old row loads as the default instead of failing
    private String stormPace;
    private Double stormFinalRadiusMeters;

    @ElementCollection
    @CollectionTable(name = "room_allowed_powerups", joinColumns = @JoinColumn(name = "room_id"))
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "powerup")
    @Column(name = "allowed", nullable = false)
    private Map<Powerup, Boolean> powerupsAllowed = new HashMap<>();

    public GameSettingsJpaEmbeddable() {}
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
    public String getTeamPowerupSettingsJson() { return teamPowerupSettingsJson; }
    public void setTeamPowerupSettingsJson(String v) { teamPowerupSettingsJson = v; }
    public int getUavCooldownSeconds() { return uavCooldownSeconds; }
    public void setUavCooldownSeconds(int v) { uavCooldownSeconds = v; }
    public int getUavDurationSeconds() { return uavDurationSeconds; }
    public void setUavDurationSeconds(int v) { uavDurationSeconds = v; }
    public Integer getSeekAndDestroyCooldownSeconds() { return seekAndDestroyCooldownSeconds; }
    public void setSeekAndDestroyCooldownSeconds(int v) { seekAndDestroyCooldownSeconds = v; }
    public Integer getSeekAndDestroyDurationSeconds() { return seekAndDestroyDurationSeconds; }
    public void setSeekAndDestroyDurationSeconds(int v) { seekAndDestroyDurationSeconds = v; }
    public Boolean getStormEnabled() { return stormEnabled; }
    public void setStormEnabled(Boolean v) { stormEnabled = v; }
    public Integer getStormPhases() { return stormPhases; }
    public void setStormPhases(Integer v) { stormPhases = v; }
    public String getStormPace() { return stormPace; }
    public void setStormPace(String v) { stormPace = v; }
    public Double getStormFinalRadiusMeters() { return stormFinalRadiusMeters; }
    public void setStormFinalRadiusMeters(Double v) { stormFinalRadiusMeters = v; }
    public Map<Powerup, Boolean> getPowerupsAllowed() { return powerupsAllowed; }
    public void setPowerupsAllowed(Map<Powerup, Boolean> v) { powerupsAllowed = v == null ? new HashMap<>() : new HashMap<>(v); }
}
