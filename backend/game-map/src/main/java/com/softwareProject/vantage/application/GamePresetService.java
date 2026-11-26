
package com.softwareProject.vantage.application;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.softwareProject.vantage.application.exceptions.PresetAccessDeniedException;
import com.softwareProject.vantage.application.exceptions.PresetNotFoundException;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.softwareProject.vantage.domain.model.DefaultGamePresets;
import com.softwareProject.vantage.domain.model.GamePreset;
import com.softwareProject.vantage.domain.model.GameSettings;
import com.softwareProject.vantage.domain.model.PlayerId;
import com.softwareProject.vantage.domain.repository.GamePresetRepository;

/**
 * Use cases for game presets: keeping the built-in defaults in step with {@link DefaultGamePresets}, and letting a
 * signed-in host list, create, read, update and delete their own presets.
 * <p>
 * Hosts can read the defaults but never change them, and can only reach the custom presets they own.
 */
@Service
@Transactional
public class GamePresetService {

    private final GamePresetRepository presetRepository;

    /**
     * Creates the service.
     *
     * @param presetRepository where presets are stored
     */
    public GamePresetService(GamePresetRepository presetRepository) {
        this.presetRepository = presetRepository;
    }

    /**
     * Brings the stored default presets in line with {@link DefaultGamePresets} once the application has started.
     * <p>
     * Each default in the catalogue is created, or has its settings refreshed while keeping its id, and stored
     * defaults that are no longer in the catalogue are deleted. Hosts' custom presets are never touched.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void syncDefaultPresets() {

        List<GamePreset> defaults = DefaultGamePresets.all();

        defaults.forEach(this::saveDefault);
        removeRetiredDefaults(defaults);
    }

    // Create the default, or refresh its settings while keeping its ID
    private void saveDefault(GamePreset preset) {

        Long existingId = presetRepository
                .findDefaultByName(preset.getName())
                .map(GamePreset::getId)
                .orElse(null);

        presetRepository.save(new GamePreset(
                existingId,
                preset.getName(),
                null,
                preset.getSettings()
        ));
    }

    // Delete stored defaults that are no longer in the catalogue
    private void removeRetiredDefaults(List<GamePreset> defaults) {

        Set<String> currentNames = defaults.stream()
                .map(GamePreset::getName)
                .collect(Collectors.toSet());

        presetRepository.findDefaults().stream()
                .filter(stored -> !currentNames.contains(stored.getName()))
                .forEach(stored -> presetRepository.deleteById(stored.getId()));
    }

    /**
     * Lists the built-in default presets.
     *
     * @return every default preset
     */
    @Transactional(readOnly = true)
    public List<GamePreset> getDefaultPresets() {
        return presetRepository.findDefaults();
    }

    /**
     * Creates a custom preset owned by the signed-in host.
     * <p>
     * The settings are copied, so later changes to the object passed in don't affect the stored preset.
     *
     * @param hostId   the id of the signed-in host, who becomes the owner
     * @param name     the preset's name
     * @param settings the game settings to save
     * @return the saved preset, with its new id
     * @throws IllegalArgumentException if {@code hostId} is missing, the name is blank, or the settings are
     *                                  missing or invalid
     */
    public GamePreset createPreset(PlayerId hostId, String name, GameSettings settings) {

        requireHost(hostId);
        GamePreset newPreset = new GamePreset(null, name, hostId, settings);
        validatePreset(newPreset);

        return presetRepository.save(new GamePreset(
                null,
                newPreset.getName(),
                hostId,
                copySettings(newPreset.getSettings())
        ));
    }

    /**
     * Lists every preset a host can use: the defaults first, then the host's own.
     *
     * @param hostId the id of the signed-in host
     * @return the default presets followed by the host's custom presets
     * @throws IllegalArgumentException if {@code hostId} is missing
     */
    @Transactional(readOnly = true)
    public List<GamePreset> getAvailablePresets(PlayerId hostId) {

        requireHost(hostId);

        return Stream.concat(
                presetRepository.findDefaults().stream(),
                presetRepository.findByHostId(hostId).stream()
        ).toList();
    }

    /**
     * Gets a preset by id, if it is a default or one of the host's own.
     *
     * @param id     the preset's id
     * @param hostId the id of the signed-in host
     * @return the preset
     * @throws IllegalArgumentException    if {@code hostId} is missing
     * @throws PresetNotFoundException     if there is no preset with that id
     * @throws PresetAccessDeniedException if the preset belongs to another host
     */
    @Transactional(readOnly = true)
    public GamePreset getPreset(Long id, PlayerId hostId) {

        requireHost(hostId);
        GamePreset preset = findPreset(id);

        if (preset.hasOwner()) {
            checkHost(preset, hostId);
        }

        return preset;
    }

    /**
     * Replaces the name and settings of one of the host's presets. Its id and owner stay the same.
     *
     * @param id       the preset's id
     * @param hostId   the id of the signed-in host
     * @param name     the new name
     * @param settings the new game settings; they are copied before saving
     * @return the updated preset
     * @throws IllegalArgumentException    if {@code hostId} is missing, the name is blank, or the settings are
     *                                     missing or invalid
     * @throws PresetNotFoundException     if there is no preset with that id
     * @throws PresetAccessDeniedException if the preset is a default or belongs to another host
     */
    public GamePreset updatePreset(Long id, PlayerId hostId, String name, GameSettings settings) {

        requireHost(hostId);
        GamePreset existing = findPreset(id);

        if (!existing.hasOwner()) {
            throw new PresetAccessDeniedException("Default presets cannot be edited");
        }

        checkHost(existing, hostId);
        GamePreset updated = new GamePreset(id, name, hostId, settings);
        validatePreset(updated);

        return presetRepository.save(new GamePreset(
                id,
                updated.getName(),
                existing.getHostId(),
                copySettings(updated.getSettings())
        ));
    }

    /**
     * Deletes one of the host's presets.
     *
     * @param id     the preset's id
     * @param hostId the id of the signed-in host
     * @throws IllegalArgumentException    if {@code hostId} is missing
     * @throws PresetNotFoundException     if there is no preset with that id
     * @throws PresetAccessDeniedException if the preset is a default or belongs to another host
     */
    public void deletePreset(Long id, PlayerId hostId) {

        requireHost(hostId);
        GamePreset existing = findPreset(id);

        if (!existing.hasOwner()) {
            throw new PresetAccessDeniedException("Default presets cannot be deleted");
        }

        checkHost(existing, hostId);

        presetRepository.deleteById(id);
    }

    private GamePreset findPreset(Long id) {

        return presetRepository.findById(id)
                .orElseThrow(() -> new PresetNotFoundException(id));
    }

    // The host is the signed-in account, so it always exists; this only guards against a missing id
    private void requireHost(PlayerId hostId) {

        if (hostId == null) {
            throw new IllegalArgumentException("Host ID is required");
        }
    }

    private void checkHost(GamePreset preset, PlayerId hostId) {

        if (!preset.belongsTo(hostId)) {
            throw new PresetAccessDeniedException("Host does not own this preset");
        }
    }

    private void validatePreset(GamePreset preset) {

        if (preset == null ||
                preset.getName() == null ||
                preset.getName().isBlank()) {
            throw new IllegalArgumentException("Preset name is required");
        }

        if (preset.getSettings() == null) {
            throw new IllegalArgumentException("Game settings are required");
        }

        GameSettings settings = preset.getSettings();

        if (settings.getPlayerLimit() < GameSettings.MIN_PLAYERS ||
                settings.getPlayerLimit() > GameSettings.MAX_PLAYERS) {
            throw new IllegalArgumentException("Invalid player limit");
        }

        double accuracy = settings.getLocationAccuracy().meters();
        if (accuracy < GameSettings.MIN_LOCATION_ACCURACY ||
                accuracy > GameSettings.MAX_LOCATION_ACCURACY) {
            throw new IllegalArgumentException("Invalid location accuracy");
        }

        if (settings.getTeamSize() < 0 ||
                settings.getTeamSize() > settings.getPlayerLimit()) {
            throw new IllegalArgumentException("Invalid team size");
        }

        settings.validate();
    }

    private GameSettings copySettings(GameSettings original) {
        return new GameSettings(original);
    }
}
