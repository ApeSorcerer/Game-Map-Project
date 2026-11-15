package com.softwareProject.game_map.domain.model;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

/**
 * A host who signs in with a username and password, so what they own (custom presets) outlives any
 * single room and only they can reach it. Its id is the player id the host takes in every room they create.
 */
public final class HostAccount {

    public static final int MAX_USERNAME_LENGTH = 24;
    public static final int MIN_PASSWORD_LENGTH = 8;
    // Password hashing only reads this many bytes, so anything longer would be silently cut short.
    public static final int MAX_PASSWORD_BYTES = 72;

    private final PlayerId id;
    private final String username;
    // Null only for accounts made before hosts had passwords; see unclaimed().
    private final PasswordHash passwordHash;

    private HostAccount(PlayerId id, String username, PasswordHash passwordHash) {
        if (id == null) {
            throw new IllegalArgumentException("Host ID is required");
        }
        this.id = id;
        this.username = normalizeUsername(username);
        this.passwordHash = passwordHash;
    }

    /** An account its host can sign in to with the password behind {@code passwordHash}. */
    public static HostAccount registered(PlayerId id, String username, PasswordHash passwordHash) {
        if (passwordHash == null) {
            throw new IllegalArgumentException("Password is required");
        }
        return new HostAccount(id, username, passwordHash);
    }

    /**
     * An account from before hosts had passwords. Nobody can sign in to it until someone registers its
     * username, which claims it (and the presets it already owns).
     */
    public static HostAccount unclaimed(PlayerId id, String username) {
        return new HostAccount(id, username, null);
    }

    /** Usernames match regardless of surrounding spaces or letter case ("Alex " is "alex"). */
    public static String normalizeUsername(String username) {
        if (username == null || username.isBlank() || username.trim().length() > MAX_USERNAME_LENGTH) {
            throw new IllegalArgumentException("Username must be 1 to " + MAX_USERNAME_LENGTH + " characters");
        }
        return username.trim().toLowerCase(Locale.ROOT);
    }

    /** The rules a new password must meet; existing passwords are only ever compared, never re-checked. */
    public static void validateNewPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        if (password.isBlank()) {
            throw new IllegalArgumentException("Password cannot be only spaces");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new IllegalArgumentException("Password is too long");
        }
    }

    public boolean isClaimed() {
        return passwordHash != null;
    }

    /** Gives an unclaimed account its first password, keeping its id so its presets stay with it. */
    public HostAccount claim(PasswordHash passwordHash) {
        if (isClaimed()) {
            throw new IllegalStateException("This account already has a password");
        }
        return registered(id, username, passwordHash);
    }

    public PlayerId getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public Optional<PasswordHash> getPasswordHash() {
        return Optional.ofNullable(passwordHash);
    }
}
