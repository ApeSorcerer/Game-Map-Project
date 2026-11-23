package com.softwareProject.game_map.application;

/** Thrown when no preset has the requested id. */
public class PresetNotFoundException extends RuntimeException {
    /**
     * Creates the exception.
     *
     * @param presetId the id that was looked up
     */
    public PresetNotFoundException(Long presetId) {
        super("Preset not found: " + presetId);
    }
}
