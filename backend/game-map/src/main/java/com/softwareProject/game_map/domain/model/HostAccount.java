package com.softwareProject.game_map.domain.model;

import java.util.Locale;

/**
 * A host recognised by their username, so what they own (custom presets) outlives any single room.
 * Its id is the player id the host takes in every room they create.
 */
public final class HostAccount {

    public static final int MAX_USERNAME_LENGTH = 24;

    private final PlayerId id;
    private final String username;

    public HostAccount(PlayerId id, String username) {
        if (id == null) {
            throw new IllegalArgumentException("Host ID is required");
        }
        this.id = id;
        this.username = normalizeUsername(username);
    }

    /** Usernames match regardless of surrounding spaces or letter case ("Alex " is "alex"). */
    public static String normalizeUsername(String username) {
        if (username == null || username.isBlank() || username.trim().length() > MAX_USERNAME_LENGTH) {
            throw new IllegalArgumentException("Username must be 1 to " + MAX_USERNAME_LENGTH + " characters");
        }
        return username.trim().toLowerCase(Locale.ROOT);
    }

    public PlayerId getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }
}
