
package com.softwareProject.game_map.domain.model;

public class GamePreset {

    private Long id;
    private String name;
    private String hostId;
    private GameSettings settings;

    public GamePreset() {
    }

    public GamePreset(Long id, String name, String hostId,
                      GameSettings settings) {
        this.id = id;
        this.name = name;
        this.hostId = hostId;
        this.settings = settings;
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

    public String getHostId() {
        return hostId;
    }

    public void setHostId(String hostId) {
        this.hostId = hostId;
    }

    public GameSettings getSettings() {
        return settings;
    }

    public void setSettings(GameSettings settings) {
        this.settings = settings;
    }
}
