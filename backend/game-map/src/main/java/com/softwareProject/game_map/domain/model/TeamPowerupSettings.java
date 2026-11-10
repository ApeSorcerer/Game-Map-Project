package com.softwareProject.game_map.domain.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.HashMap;
import java.util.Map;

/** Powerup permissions and timing overrides for one team. */
public class TeamPowerupSettings {
    private Map<Powerup, Boolean> allowedPowerups = new HashMap<>();
    private int UAV_cooldown_seconds = 300;
    private int UAV_duration_seconds = 30;
    private int SeekAndDestroy_cooldown_seconds = 300;
    private int SeekAndDestroy_duration_seconds = 30;

    public TeamPowerupSettings() {}

    public TeamPowerupSettings(TeamPowerupSettings other) {
        this.allowedPowerups = other == null || other.allowedPowerups == null
                ? new HashMap<>() : new HashMap<>(other.allowedPowerups);
        if (other != null) {
            this.UAV_cooldown_seconds = other.UAV_cooldown_seconds;
            this.UAV_duration_seconds = other.UAV_duration_seconds;
            this.SeekAndDestroy_cooldown_seconds = other.SeekAndDestroy_cooldown_seconds;
            this.SeekAndDestroy_duration_seconds = other.SeekAndDestroy_duration_seconds;
        }
    }

    public Map<Powerup, Boolean> getAllowedPowerups() {
        return Map.copyOf(allowedPowerups);
    }

    public void setAllowedPowerups(Map<Powerup, Boolean> allowedPowerups) {
        this.allowedPowerups = allowedPowerups == null ? new HashMap<>() : new HashMap<>(allowedPowerups);
    }

    public int getUAV_cooldown_seconds() { return UAV_cooldown_seconds; }
    public void setUAV_cooldown_seconds(int seconds) { UAV_cooldown_seconds = seconds; }
    public int getUAV_duration_seconds() { return UAV_duration_seconds; }
    public void setUAV_duration_seconds(int seconds) { UAV_duration_seconds = seconds; }
    @JsonProperty("SeekAndDestroy_cooldown_seconds")
    public int getSeekAndDestroy_cooldown_seconds() { return SeekAndDestroy_cooldown_seconds; }
    @JsonProperty("SeekAndDestroy_cooldown_seconds")
    public void setSeekAndDestroy_cooldown_seconds(int seconds) { SeekAndDestroy_cooldown_seconds = seconds; }
    @JsonProperty("SeekAndDestroy_duration_seconds")
    public int getSeekAndDestroy_duration_seconds() { return SeekAndDestroy_duration_seconds; }
    @JsonProperty("SeekAndDestroy_duration_seconds")
    public void setSeekAndDestroy_duration_seconds(int seconds) { SeekAndDestroy_duration_seconds = seconds; }

    public void validate() {
        if (UAV_cooldown_seconds < 0 || UAV_duration_seconds < 1) {
            throw new IllegalArgumentException("Team UAV settings must use a positive duration and a non-negative cooldown");
        }
        if (SeekAndDestroy_cooldown_seconds < 0 || SeekAndDestroy_duration_seconds < 1) {
            throw new IllegalArgumentException("Team Seek and Destroy settings must use a positive duration and a non-negative cooldown");
        }
    }
}
