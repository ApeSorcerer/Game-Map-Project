
package com.softwareProject.game_map.adapters.persistence.entities;

import jakarta.persistence.AssociationOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.Table;

@Entity
@Table(name = "game_presets")
public class GamePresetJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(name = "host_id")
    private String hostId;

    @Embedded
    @AssociationOverride(
        name = "powerupsAllowed",
        joinTable = @JoinTable(name = "preset_allowed_powerups", joinColumns = @JoinColumn(name = "preset_id"))
    )
    private GameSettingsJpaEmbeddable settings;

    public GamePresetJpaEntity() {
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

    public GameSettingsJpaEmbeddable getSettings() {
        return settings;
    }

    public void setSettings(GameSettingsJpaEmbeddable settings) {
        this.settings = settings;
    }
}
