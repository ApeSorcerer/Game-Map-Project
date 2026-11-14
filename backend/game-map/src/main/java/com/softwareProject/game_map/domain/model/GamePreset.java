
package com.softwareProject.game_map.domain.model;

/**
 * A named set of game settings. Default presets have no host; custom presets belong to the
 * {@link HostAccount} whose id is {@code hostId}.
 */
public class GamePreset {

    private Long id;
    private String name;
    private PlayerId hostId;
    private GameSettings settings;

    public GamePreset() {
    }

    public GamePreset(Long id, String name, PlayerId hostId,
                      GameSettings settings) {
        this.id = id;
        this.name = name;
        this.hostId = hostId;
        this.settings = settings;
    }

    // Not bean-style names, so they don't show up as JSON properties.
    public boolean hasOwner() {
        return hostId != null;
    }

    public boolean belongsTo(PlayerId host) {
        return hostId != null && hostId.equals(host);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public PlayerId getHostId() {
        return hostId;
    }

    public void setHostId(PlayerId hostId) {
        this.hostId = hostId;
    }

    public GameSettings getSettings() {
        return settings;
    }

    public void setSettings(GameSettings settings) {
        this.settings = settings;
    }
}
