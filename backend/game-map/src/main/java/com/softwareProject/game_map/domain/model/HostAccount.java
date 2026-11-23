package com.softwareProject.game_map.domain.model;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

/**
 * A host who signs in with a username and password, so what they own (custom presets) outlives any
 * single room and only they can reach it. Its id is the player id the host takes in every room they create.
 */
public final class HostAccount {

    /** Longest username allowed, in characters, once surrounding spaces are trimmed. */
    public static final int MAX_USERNAME_LENGTH = 24;
    /** Shortest password a host can register with, in characters. */
    public static final int MIN_PASSWORD_LENGTH = 8;
    /**
     * Longest password allowed, in UTF-8 bytes. Password hashing only reads this many bytes, so anything
     * longer would be silently cut short.
     */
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

    /**
     * An account its host can sign in to with the password behind {@code passwordHash}.
     *
     * @param id           the host's id, which is also their player id in every room they create
     * @param username     the username; it is normalized with {@link #normalizeUsername(String)}
     * @param passwordHash the hash of the host's password
     * @return the registered account
     * @throws IllegalArgumentException if any argument is missing or the username is invalid
     */
    public static HostAccount registered(PlayerId id, String username, PasswordHash passwordHash) {
        if (passwordHash == null) {
            throw new IllegalArgumentException("Password is required");
        }
        return new HostAccount(id, username, passwordHash);
    }

    /**
     * An account from before hosts had passwords. Nobody can sign in to it until someone registers its
     * username, which claims it (and the presets it already owns).
     *
     * @param id       the host's id
     * @param username the username; it is normalized with {@link #normalizeUsername(String)}
     * @return an account with no password
     * @throws IllegalArgumentException if the id is missing or the username is invalid
     */
    public static HostAccount unclaimed(PlayerId id, String username) {
        return new HostAccount(id, username, null);
    }

    /**
     * Usernames match regardless of surrounding spaces or letter case ("Alex " is "alex").
     *
     * @param username the username as typed
     * @return the username, trimmed and in lower case
     * @throws IllegalArgumentException if the username is missing, blank or longer than
     *                                  {@link #MAX_USERNAME_LENGTH} characters
     */
    public static String normalizeUsername(String username) {
        if (username == null || username.isBlank() || username.trim().length() > MAX_USERNAME_LENGTH) {
            throw new IllegalArgumentException("Username must be 1 to " + MAX_USERNAME_LENGTH + " characters");
        }
        return username.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * The rules a new password must meet; existing passwords are only ever compared, never re-checked.
     *
     * @param password the password as typed
     * @throws IllegalArgumentException if the password is shorter than {@link #MIN_PASSWORD_LENGTH} characters,
     *                                  only spaces, or longer than {@link #MAX_PASSWORD_BYTES} bytes
     */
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

    /**
     * Tells whether the account has a password, so its host can sign in to it.
     *
     * @return {@code true} if the account has a password; {@code false} if it is unclaimed
     */
    public boolean isClaimed() {
        return passwordHash != null;
    }

    /**
     * Gives an unclaimed account its first password, keeping its id so its presets stay with it.
     *
     * @param passwordHash the hash of the new password
     * @return a registered account with the same id and username
     * @throws IllegalStateException    if the account already has a password
     * @throws IllegalArgumentException if {@code passwordHash} is missing
     */
    public HostAccount claim(PasswordHash passwordHash) {
        if (isClaimed()) {
            throw new IllegalStateException("This account already has a password");
        }
        return registered(id, username, passwordHash);
    }

    /** {@return the host's id, which is also their player id in every room they create} */
    public PlayerId getId() {
        return id;
    }

    /** {@return the username, trimmed and in lower case} */
    public String getUsername() {
        return username;
    }

    /** {@return the password hash, or empty if the account is unclaimed} */
    public Optional<PasswordHash> getPasswordHash() {
        return Optional.ofNullable(passwordHash);
    }
}
