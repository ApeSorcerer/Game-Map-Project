package com.softwareProject.game_map.domain.model;

import java.time.Instant;

public final class HostSession {

    private final String tokenHash;
    private final PlayerId hostId;
    private final Instant expiresAt;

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

    public boolean isExpiredAt(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public PlayerId getHostId() {
        return hostId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
