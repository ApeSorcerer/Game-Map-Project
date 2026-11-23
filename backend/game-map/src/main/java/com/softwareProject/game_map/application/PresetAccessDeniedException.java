package com.softwareProject.game_map.application;

/** Thrown when a host tries to change a preset they are not allowed to (a default, or another host's). */
public class PresetAccessDeniedException extends RuntimeException {
    /**
     * Creates the exception.
     *
     * @param message why the change was refused; it is sent back to the browser
     */
    public PresetAccessDeniedException(String message) {
        super(message);
    }
}
