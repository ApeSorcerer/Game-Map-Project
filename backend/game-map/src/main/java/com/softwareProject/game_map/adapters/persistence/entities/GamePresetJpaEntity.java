
package com.softwareProject.game_map.adapters.persistence.entities;

import jakarta.persistence.AssociationOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "game_presets")
public class GamePresetJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    // Null for default presets.
    @Column(name = "host_id")
    private Long hostId;

    // Read-only view of host_id: gives the column its foreign key to the owning host account,
    // which outlives the host's rooms.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "host_id", insertable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_game_presets_host"))
    private HostAccountJpaEntity host;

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

    public Long getHostId() {
        return hostId;
    }

    public void setHostId(Long hostId) {
        this.hostId = hostId;
    }

    public GameSettingsJpaEmbeddable getSettings() {
        return settings;
    }

    public void setSettings(GameSettingsJpaEmbeddable settings) {
        this.settings = settings;
    }
}
