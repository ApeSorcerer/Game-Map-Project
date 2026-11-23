package com.softwareProject.game_map.domain.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.HashMap;
import java.util.Map;

/** Stores power-up permissions and duration or cooldown overrides for one team. */
public class TeamPowerupSettings {
    private Map<Powerup, Boolean> allowedPowerups = new HashMap<>();
    private int UAV_cooldown_seconds = 300;
    private int UAV_duration_seconds = 30;
    private int SeekAndDestroy_cooldown_seconds = 300;
    private int SeekAndDestroy_duration_seconds = 30;

    /** Creates settings with default durations, cooldowns, and no team-specific permissions. */
    public TeamPowerupSettings() {}

    /** Creates a copy of another team's power-up settings. */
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

    /** Returns the configured power-up permission overrides. */
    public Map<Powerup, Boolean> getAllowedPowerups() {
        return Map.copyOf(allowedPowerups);
    }

    /** Replaces the configured power-up permission overrides. */
    public void setAllowedPowerups(Map<Powerup, Boolean> allowedPowerups) {
        this.allowedPowerups = allowedPowerups == null ? new HashMap<>() : new HashMap<>(allowedPowerups);
    }

    /** Returns the UAV cooldown in seconds. */
    public int getUAV_cooldown_seconds() { return UAV_cooldown_seconds; }
    /** Sets the UAV cooldown in seconds. */
    public void setUAV_cooldown_seconds(int seconds) { UAV_cooldown_seconds = seconds; }
    /** Returns the UAV duration in seconds. */
    public int getUAV_duration_seconds() { return UAV_duration_seconds; }
    /** Sets the UAV duration in seconds. */
    public void setUAV_duration_seconds(int seconds) { UAV_duration_seconds = seconds; }
    @JsonProperty("SeekAndDestroy_cooldown_seconds")
    /** Returns the Seek and Destroy cooldown in seconds. */
    public int getSeekAndDestroy_cooldown_seconds() { return SeekAndDestroy_cooldown_seconds; }
    @JsonProperty("SeekAndDestroy_cooldown_seconds")
    /** Sets the Seek and Destroy cooldown in seconds. */
    public void setSeekAndDestroy_cooldown_seconds(int seconds) { SeekAndDestroy_cooldown_seconds = seconds; }
    @JsonProperty("SeekAndDestroy_duration_seconds")
    /** Returns the Seek and Destroy duration in seconds. */
    public int getSeekAndDestroy_duration_seconds() { return SeekAndDestroy_duration_seconds; }
    @JsonProperty("SeekAndDestroy_duration_seconds")
    /** Sets the Seek and Destroy duration in seconds. */
    public void setSeekAndDestroy_duration_seconds(int seconds) { SeekAndDestroy_duration_seconds = seconds; }

    /** Checks that configured durations and cooldowns use valid values. */
    public void validate() {
        if (UAV_cooldown_seconds < 0 || UAV_duration_seconds < 1) {
            throw new IllegalArgumentException("Team UAV settings must use a positive duration and a non-negative cooldown");
        }
        if (SeekAndDestroy_cooldown_seconds < 0 || SeekAndDestroy_duration_seconds < 1) {
            throw new IllegalArgumentException("Team Seek and Destroy settings must use a positive duration and a non-negative cooldown");
        }
    }
}
