
package com.softwareProject.game_map.domain.repository;

import java.util.List;
import java.util.Optional;

import com.softwareProject.game_map.domain.model.GamePreset;
import com.softwareProject.game_map.domain.model.PlayerId;

/**
 * Stores game presets: both the built-in defaults, which have no host, and hosts' custom presets.
 */
public interface GamePresetRepository {

    /**
     * Saves a preset, creating it if it has no id and replacing the stored one otherwise.
     *
     * @param preset the preset to save
     * @return the saved preset, with its id set
     */
    GamePreset save(GamePreset preset);

    /**
     * Finds a preset by id, whoever owns it.
     *
     * @param id the preset's id
     * @return the preset, or empty if there is none with that id
     */
    Optional<GamePreset> findById(Long id);

    /**
     * Finds every stored preset, defaults and custom ones alike.
     *
     * @return all presets
     */
    List<GamePreset> findAll();

    /**
     * Finds the custom presets a host owns.
     *
     * @param hostId the owning host's id
     * @return the host's presets; empty if they have none
     */
    List<GamePreset> findByHostId(PlayerId hostId);

    /**
     * Finds the built-in default presets.
     *
     * @return every preset with no host
     */
    List<GamePreset> findDefaults();

    /**
     * Finds a default preset by its exact name. Custom presets with the same name are ignored.
     *
     * @param name the default preset's name
     * @return the default preset, or empty if there is none with that name
     */
    Optional<GamePreset> findDefaultByName(String name);

    /**
     * Deletes a preset.
     *
     * @param id the id of the preset to delete
     */
    void deleteById(Long id);
}
