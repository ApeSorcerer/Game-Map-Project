package com.softwareProject.game_map.domain.model;

import java.time.Instant;

/**
 * A host's sign-in on one browser. It lasts until it expires or the host signs out on that browser.
 * <p>
 * Only a hash of the sign-in token is kept, so stored sessions can't be used to sign in.
 */
public final class HostSession {

    private final String tokenHash;
    private final PlayerId hostId;
    private final Instant expiresAt;

    /**
     * Creates a session.
     *
     * @param tokenHash the hash of the sign-in token
     * @param hostId    the id of the signed-in host
     * @param expiresAt when the session stops being valid
     * @throws IllegalArgumentException if any argument is missing, or {@code tokenHash} is blank
     */
    public HostSession(String tokenHash, PlayerId hostId, Instant expiresAt) {
        if (tokenHash == null || tokenHash.isBlank()) {
            throw new IllegalArgumentException("Session token hash is required");
        }
        if (hostId == null) {
            throw new IllegalArgumentException("Host ID is required");
        }
        if (expiresAt == null) {
            throw new IllegalArgumentException("Session expiry is required");
        }
        this.tokenHash = tokenHash;
        this.hostId = hostId;
        this.expiresAt = expiresAt;
    }

    /**
     * Tells whether the session has expired. It counts as expired from the moment {@code expiresAt} is reached.
     *
     * @param now the current time
     * @return {@code true} if the session is no longer valid at {@code now}
     */
    public boolean isExpiredAt(Instant now) {
        return !now.isBefore(expiresAt);
    }

    /** {@return the hash of the sign-in token} */
    public String getTokenHash() {
        return tokenHash;
    }

    /** {@return the id of the signed-in host} */
    public PlayerId getHostId() {
        return hostId;
    }

    /** {@return when the session stops being valid} */
    public Instant getExpiresAt() {
        return expiresAt;
    }
}
