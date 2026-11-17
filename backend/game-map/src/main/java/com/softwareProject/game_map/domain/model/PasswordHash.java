package com.softwareProject.game_map.domain.model;

/** A one-way hash of a host's password. The password itself is never stored. */
public record PasswordHash(String value) {
    public PasswordHash {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Password hash is required");
        }
    }

    // Keeps the hash out of logs and error messages.
    @Override
    public String toString() {
        return "PasswordHash[hidden]";
    }
}
