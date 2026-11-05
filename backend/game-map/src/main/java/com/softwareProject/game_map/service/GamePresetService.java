
package com.softwareProject.game_map.service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.softwareProject.game_map.model.DefaultGamePresets;
import com.softwareProject.game_map.model.GamePreset;
import com.softwareProject.game_map.model.GamePresetRepository;
import com.softwareProject.game_map.model.GameSettings;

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

    // Create custom preset
    public GamePreset createPreset(GamePreset preset) {

        validatePreset(preset);

        if (preset.getHostId() == null ||
                preset.getHostId().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Host ID is required"
            );
        }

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
    public List<GamePreset> getPresetsByHost(String hostId) {
        return presetRepository.findByHostId(hostId);
    }

    // Get every stored preset, default and custom (admin use)
    @Transactional(readOnly = true)
    public List<GamePreset> getAllPresets() {
        return presetRepository.findAll();
    }

    // Get every preset a host can use: defaults first, then their own
    @Transactional(readOnly = true)
    public List<GamePreset> getAvailablePresets(String hostId) {

        if (hostId == null || hostId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Host ID is required"
            );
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
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Preset not found"
                        )
                );
    }

    // Update existing preset
    public GamePreset updatePreset(
            Long id, GamePreset updatedPreset) {

        GamePreset existing = getPreset(id);

        if (existing.getHostId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Default presets cannot be edited"
            );
        }

        if (updatedPreset == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Preset is required"
            );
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
    public void deletePreset(Long id, String hostId) {

        GamePreset existing = getPreset(id);

        if (existing.getHostId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Default presets cannot be deleted"
            );
        }

        checkHost(existing, hostId);

        presetRepository.deleteById(id);
    }

    private void checkHost(GamePreset preset, String hostId) {

        if (hostId == null ||
                !hostId.equals(preset.getHostId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Host does not own this preset"
            );
        }
    }

    private void validatePreset(GamePreset preset) {

        if (preset == null ||
                preset.getName() == null ||
                preset.getName().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Preset name is required"
            );
        }

        if (preset.getSettings() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Game settings are required"
            );
        }

        GameSettings settings = preset.getSettings();

        if (settings.getPlayerLimit() < GameSettings.MIN_PLAYERS ||
                settings.getPlayerLimit() > GameSettings.MAX_PLAYERS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid player limit"
            );
        }

        if (settings.getLocationAccuracy() <
                    GameSettings.MIN_LOCATION_ACCURACY ||
                settings.getLocationAccuracy() >
                    GameSettings.MAX_LOCATION_ACCURACY) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid location accuracy"
            );
        }

        if (settings.getTeamSize() < 0 ||
                settings.getTeamSize() > settings.getPlayerLimit()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid team size"
            );
        }

        try {
            settings.validate();
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    ex.getMessage(),
                    ex
            );
        }
    }

    private GameSettings copySettings(GameSettings original) {
        return new GameSettings(original);
    }
}
