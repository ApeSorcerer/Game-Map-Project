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
    private boolean teamVisibilityCustomized;
    @Column(name = "team_visibility_json", columnDefinition = "TEXT")
    private String teamVisibilityJson;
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
    // nullable so rows saved before the storm still load
    private Boolean stormEnabled;
    private String stormPace;
    private Integer stormPhases;
    private Double stormFinalRadiusMeters;

    // Collection table is owner-specific: each owning entity sets it via @AssociationOverride.
    @ElementCollection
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
    public boolean isTeamVisibilityCustomized() { return teamVisibilityCustomized; }
    public void setTeamVisibilityCustomized(boolean v) { teamVisibilityCustomized = v; }
    public String getTeamVisibilityJson() { return teamVisibilityJson; }
    public void setTeamVisibilityJson(String v) { teamVisibilityJson = v; }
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
    public String getStormPace() { return stormPace; }
    public void setStormPace(String v) { stormPace = v; }
    public Integer getStormPhases() { return stormPhases; }
    public void setStormPhases(Integer v) { stormPhases = v; }
    public Double getStormFinalRadiusMeters() { return stormFinalRadiusMeters; }
    public void setStormFinalRadiusMeters(Double v) { stormFinalRadiusMeters = v; }
    public Map<Powerup, Boolean> getPowerupsAllowed() { return powerupsAllowed; }
    public void setPowerupsAllowed(Map<Powerup, Boolean> v) { powerupsAllowed = v == null ? new HashMap<>() : new HashMap<>(v); }
}
