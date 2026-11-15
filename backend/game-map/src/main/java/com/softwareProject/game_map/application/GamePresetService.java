
package com.softwareProject.game_map.application;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.softwareProject.game_map.domain.model.DefaultGamePresets;
import com.softwareProject.game_map.domain.model.GamePreset;
import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.repository.GamePresetRepository;

@Service
@Transactional
public class GamePresetService {

    private final GamePresetRepository presetRepository;

    public GamePresetService(GamePresetRepository presetRepository) {
        this.presetRepository = presetRepository;
    }

    // Sync default presets with the catalogue when application starts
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

    // Get default presets
    @Transactional(readOnly = true)
    public List<GamePreset> getDefaultPresets() {
        return presetRepository.findDefaults();
    }

    // Create a custom preset owned by the signed-in host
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

    // Get every preset a host can use: defaults first, then their own
    @Transactional(readOnly = true)
    public List<GamePreset> getAvailablePresets(PlayerId hostId) {

        requireHost(hostId);

        return Stream.concat(
                presetRepository.findDefaults().stream(),
                presetRepository.findByHostId(hostId).stream()
        ).toList();
    }

    // Get a preset by ID, if it's a default or the host's own
    @Transactional(readOnly = true)
    public GamePreset getPreset(Long id, PlayerId hostId) {

        requireHost(hostId);
        GamePreset preset = findPreset(id);

        if (preset.hasOwner()) {
            checkHost(preset, hostId);
        }

        return preset;
    }

    // Update one of the host's presets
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

    // Delete one of the host's presets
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
