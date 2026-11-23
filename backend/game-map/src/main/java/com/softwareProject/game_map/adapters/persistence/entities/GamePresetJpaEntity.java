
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

/**
 * Database row for a game preset, in the {@code game_presets} table. Default presets have no host id; custom ones
 * reference their owner in {@code host_accounts}. The settings are embedded in the same row, apart from the
 * allowed powerups, which go in {@code preset_allowed_powerups}.
 */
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

    /** Creates an empty entity, as JPA requires. */
    public GamePresetJpaEntity() {
    }

    /** {@return the preset's id, or {@code null} before it is first saved} */
    public Long getId() {
        return id;
    }

    /**
     * Sets the preset's id.
     *
     * @param id the preset's id
     */
    public void setId(Long id) {
        this.id = id;
    }

    /** {@return the preset's name} */
    public String getName() {
        return name;
    }

    /**
     * Sets the preset's name.
     *
     * @param name the preset's name
     */
    public void setName(String name) {
        this.name = name;
    }

    /** {@return the owning host's id, or {@code null} for a default preset} */
    public Long getHostId() {
        return hostId;
    }

    /**
     * Sets the owning host.
     *
     * @param hostId the owning host's id, or {@code null} for a default preset
     */
    public void setHostId(Long hostId) {
        this.hostId = hostId;
    }

    /** {@return the preset's embedded game settings} */
    public GameSettingsJpaEmbeddable getSettings() {
        return settings;
    }

    /**
     * Sets the preset's game settings.
     *
     * @param settings the embedded game settings
     */
    public void setSettings(GameSettingsJpaEmbeddable settings) {
        this.settings = settings;
    }
}
