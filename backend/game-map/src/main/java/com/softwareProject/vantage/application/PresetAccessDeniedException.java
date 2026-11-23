package com.softwareProject.vantage.application;

/** Thrown when a host tries to change a preset they are not allowed to (a default, or another host's). */
public class PresetAccessDeniedException extends RuntimeException {
    public PresetAccessDeniedException(String message) {
        super(message);
    }
}
