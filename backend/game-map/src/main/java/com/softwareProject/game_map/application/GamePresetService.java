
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
import com.softwareProject.game_map.domain.repository.HostAccountRepository;

@Service
@Transactional
public class GamePresetService {

    private final GamePresetRepository presetRepository;
    private final HostAccountRepository hostAccounts;

    public GamePresetService(GamePresetRepository presetRepository,
                             HostAccountRepository hostAccounts) {
        this.presetRepository = presetRepository;
        this.hostAccounts = hostAccounts;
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

    // Create custom preset
    public GamePreset createPreset(GamePreset preset) {

        validatePreset(preset);
        requireHost(preset.getHostId());

        GamePreset newPreset = new GamePreset(
                null,
                preset.getName(),
                preset.getHostId(),
                copySettings(preset.getSettings())
        );

        return presetRepository.save(newPreset);
    }

    // Get presets belonging to host
    @Transactional(readOnly = true)
    public List<GamePreset> getPresetsByHost(PlayerId hostId) {
        return presetRepository.findByHostId(hostId);
    }

    // Get every stored preset, default and custom (admin use)
    @Transactional(readOnly = true)
    public List<GamePreset> getAllPresets() {
        return presetRepository.findAll();
    }

    // Get every preset a host can use: defaults first, then their own
    @Transactional(readOnly = true)
    public List<GamePreset> getAvailablePresets(PlayerId hostId) {

        if (hostId == null) {
            throw new IllegalArgumentException("Host ID is required");
        }

        return Stream.concat(
                presetRepository.findDefaults().stream(),
                presetRepository.findByHostId(hostId).stream()
        ).toList();
    }

    // Get preset by ID
    @Transactional(readOnly = true)
    public GamePreset getPreset(Long id) {

        return presetRepository.findById(id)
                .orElseThrow(() -> new PresetNotFoundException(id));
    }

    // Update existing preset
    public GamePreset updatePreset(
            Long id, GamePreset updatedPreset) {

        GamePreset existing = getPreset(id);

        if (!existing.hasOwner()) {
            throw new PresetAccessDeniedException("Default presets cannot be edited");
        }

        if (updatedPreset == null) {
            throw new IllegalArgumentException("Preset is required");
        }

        checkHost(existing, updatedPreset.getHostId());
        validatePreset(updatedPreset);

        GamePreset saved = new GamePreset(
                id,
                updatedPreset.getName(),
                existing.getHostId(),
                copySettings(updatedPreset.getSettings())
        );

        return presetRepository.save(saved);
    }

    // Delete custom preset
    public void deletePreset(Long id, PlayerId hostId) {

        GamePreset existing = getPreset(id);

        if (!existing.hasOwner()) {
            throw new PresetAccessDeniedException("Default presets cannot be deleted");
        }

        checkHost(existing, hostId);

        presetRepository.deleteById(id);
    }

    // Custom presets must belong to a registered host, so they survive the host's rooms
    private void requireHost(PlayerId hostId) {

        if (hostId == null) {
            throw new IllegalArgumentException("Host ID is required");
        }

        if (!hostAccounts.existsById(hostId)) {
            throw new IllegalArgumentException("Unknown host: create a room first");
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
