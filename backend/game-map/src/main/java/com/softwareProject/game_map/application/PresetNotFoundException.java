package com.softwareProject.game_map.application;

public class PresetNotFoundException extends RuntimeException {
    public PresetNotFoundException(Long presetId) {
        super("Preset not found: " + presetId);
    }
}
