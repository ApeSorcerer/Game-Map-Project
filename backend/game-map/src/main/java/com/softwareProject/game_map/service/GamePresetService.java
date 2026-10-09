
package com.softwareProject.game_map.service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.softwareProject.game_map.model.GamePreset;
import com.softwareProject.game_map.model.GameSettings;
import com.softwareProject.game_map.model.LocationVisibility;

@Service
public class GamePresetService {

    private final ConcurrentHashMap<Long, GamePreset> presets =
            new ConcurrentHashMap<>();

    private final AtomicLong nextId = new AtomicLong(1);

    public GamePresetService() {
        createDefaultPresets();
    }

    private void createDefaultPresets() {

        GameSettings casual = new GameSettings();
        casual.setLocationVisibility(LocationVisibility.VICINITY);
        casual.setLocationAccuracy(250);
        casual.setPlayerLimit(10);
        casual.setPlayersChooseTeams(true);
        casual.setTeamSize(5);

        saveDefault("Casual", casual);

        GameSettings competitive = new GameSettings();
        competitive.setLocationVisibility(LocationVisibility.EXACT);
        competitive.setLocationAccuracy(50);
        competitive.setPlayerLimit(20);
        competitive.setPlayersChooseTeams(false);
        competitive.setTeamSize(4);

        saveDefault("Competitive", competitive);
    }

    private void saveDefault(String name, GameSettings settings) {
        Long id = nextId.getAndIncrement();
        presets.put(id, new GamePreset(id, name, null, settings));
    }

    // Retrieve all predefined presets
    public List<GamePreset> getDefaultPresets() {
        List<GamePreset> result = new ArrayList<>();

        for (GamePreset preset : presets.values()) {
            if (preset.getHostId() == null) {
                result.add(preset);
            }
        }

        return result;
    }

    // Create a custom preset
    public GamePreset createPreset(GamePreset preset) {
        validatePreset(preset);

        if (preset.getHostId() == null ||
                preset.getHostId().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Host ID is required"
            );
        }

        Long id = nextId.getAndIncrement();

        GamePreset saved = new GamePreset(
                id,
                preset.getName(),
                preset.getHostId(),
                copySettings(preset.getSettings())
        );

        presets.put(id, saved);
        return saved;
    }

    // Retrieve all presets for a particular host
    public List<GamePreset> getPresetsByHost(String hostId) {
        List<GamePreset> result = new ArrayList<>();

        for (GamePreset preset : presets.values()) {
            if (hostId.equals(preset.getHostId())) {
                result.add(preset);
            }
        }

        return result;
    }

    // Retrieve a particular preset
    public GamePreset getPreset(Long id) {
        GamePreset preset = presets.get(id);

        if (preset == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Preset not found"
            );
        }

        return preset;
    }

    // Update a hosts preset
    public GamePreset updatePreset(
            Long id, GamePreset updatedPreset) {

        GamePreset existing = getPreset(id);

        if (existing.getHostId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Default presets cannot be edited"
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

        presets.put(id, saved);
        return saved;
    }

    // Delete a hosts preset
    public void deletePreset(Long id, String hostId) {
        GamePreset existing = getPreset(id);

        if (existing.getHostId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Default presets cannot be deleted"
            );
        }

        checkHost(existing, hostId);
        presets.remove(id);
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
    }

    private GameSettings copySettings(GameSettings original) {
        GameSettings copy = new GameSettings();

        copy.setLocationVisibility(
                original.getLocationVisibility());
        copy.setLocationAccuracy(
                original.getLocationAccuracy());
        copy.setPlayerLimit(
                original.getPlayerLimit());
        copy.setPlayersChooseTeams(
                original.isPlayersChooseTeams());
        copy.setTeamSize(
                original.getTeamSize());

        return copy;
    }
}
