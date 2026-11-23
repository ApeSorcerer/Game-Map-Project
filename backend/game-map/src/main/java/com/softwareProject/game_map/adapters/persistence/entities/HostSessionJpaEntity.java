package com.softwareProject.game_map.adapters.persistence.entities;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Database row for a host's sign-in session, in the {@code host_sessions} table. It is keyed by the token's hash
 * and indexed by host, so a host's expired sessions can be cleared quickly.
 */
@Entity
@Table(name = "host_sessions", indexes = @Index(name = "ix_host_sessions_host", columnList = "host_id"))
public class HostSessionJpaEntity {

    // SHA-256 of the token, hex encoded; the token itself is never stored.
    @Id
    @Column(name = "token_hash", length = 64)
    private String tokenHash;

    @Column(name = "host_id", nullable = false)
    private Long hostId;

    // Read-only view of host_id: gives the column its foreign key to the signed-in host account.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "host_id", insertable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_host_sessions_host"))
    private HostAccountJpaEntity host;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    /** Creates an empty entity, as JPA requires. */
    public HostSessionJpaEntity() {}
    /** {@return the SHA-256 hash of the session's token, hex encoded} */
    public String getTokenHash() { return tokenHash; }
    /**
     * Sets the token hash.
     *
     * @param tokenHash the SHA-256 hash of the session's token, hex encoded
     */
    public void setTokenHash(String tokenHash) { this.tokenHash = tokenHash; }
    /** {@return the id of the signed-in host} */
    public Long getHostId() { return hostId; }
    /**
     * Sets the signed-in host.
     *
     * @param hostId the host's id
     */
    public void setHostId(Long hostId) { this.hostId = hostId; }
    /** {@return when the session stops being valid} */
    public Instant getExpiresAt() { return expiresAt; }
    /**
     * Sets when the session expires.
     *
     * @param expiresAt when the session stops being valid
     */
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
}
