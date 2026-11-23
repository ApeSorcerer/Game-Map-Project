
package com.softwareProject.game_map.domain.model;

/**
 * A named set of game settings a host can start a room from.
 * <p>
 * Default presets come from {@link DefaultGamePresets} and have no host. Custom presets belong to the
 * {@link HostAccount} whose id is {@code hostId}, and only that host can see, change or delete them.
 */
public class GamePreset {

    private Long id;
    private String name;
    private PlayerId hostId;
    private GameSettings settings;

    /** Creates an empty preset whose fields are filled in through the setters. */
    public GamePreset() {
    }

    /**
     * Creates a preset.
     *
     * @param id       the stored preset's id, or {@code null} if it has not been saved yet
     * @param name     the name shown to hosts
     * @param hostId   the id of the owning host, or {@code null} for a default preset
     * @param settings the game settings the preset applies
     */
    public GamePreset(Long id, String name, PlayerId hostId,
                      GameSettings settings) {
        this.id = id;
        this.name = name;
        this.hostId = hostId;
        this.settings = settings;
    }

    // Not bean-style names, so they don't show up as JSON properties.

    /**
     * Tells whether this is a host's custom preset rather than a default.
     *
     * @return {@code true} if the preset has an owning host
     */
    public boolean hasOwner() {
        return hostId != null;
    }

    /**
     * Tells whether the given host owns this preset. Default presets belong to nobody.
     *
     * @param host the host to check
     * @return {@code true} if this is a custom preset owned by {@code host}
     */
    public boolean belongsTo(PlayerId host) {
        return hostId != null && hostId.equals(host);
    }

    /** {@return the preset's id, or {@code null} if it has not been saved yet} */
    public Long getId() {
        return id;
    }

    /**
     * Sets the preset's id.
     *
     * @param id the id, or {@code null} for a preset that has not been saved yet
     */
    public void setId(Long id) {
        this.id = id;
    }

    /** {@return the name shown to hosts} */
    public String getName() {
        return name;
    }

    /**
     * Sets the name shown to hosts.
     *
     * @param name the new name
     */
    public void setName(String name) {
        this.name = name;
    }

    /** {@return the owning host's id, or {@code null} for a default preset} */
    public PlayerId getHostId() {
        return hostId;
    }

    /**
     * Sets the owning host.
     *
     * @param hostId the owning host's id; {@code null} makes this a default preset
     */
    public void setHostId(PlayerId hostId) {
        this.hostId = hostId;
    }

    /** {@return the game settings the preset applies} */
    public GameSettings getSettings() {
        return settings;
    }

    /**
     * Sets the game settings the preset applies.
     *
     * @param settings the new game settings
     */
    public void setSettings(GameSettings settings) {
        this.settings = settings;
    }
}
