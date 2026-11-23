package com.softwareProject.game_map.adapters.persistence.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Database row for a host account, in the {@code host_accounts} table. Usernames are unique, and only the
 * password's hash is stored.
 */
@Entity
@Table(name = "host_accounts", uniqueConstraints = @UniqueConstraint(name = HostAccountJpaEntity.USERNAME_CONSTRAINT, columnNames = "username"))
public class HostAccountJpaEntity {

    /** Named so a duplicate username can be told apart from other constraint violations. */
    public static final String USERNAME_CONSTRAINT = "uk_host_accounts_username";

    // Assigned by the application (not generated): it is also the host's player id in their rooms.
    @Id
    private Long id;

    @Column(nullable = false, length = 24)
    private String username;

    // Nullable only so the column can be added to tables holding accounts from before passwords;
    // those accounts are unclaimed until someone registers their username.
    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    /** Creates an empty entity, as JPA requires. */
    public HostAccountJpaEntity() {}
    /** {@return the host's id} */
    public Long getId() { return id; }
    /**
     * Sets the host's id.
     *
     * @param id the host's id
     */
    public void setId(Long id) { this.id = id; }
    /** {@return the normalized username} */
    public String getUsername() { return username; }
    /**
     * Sets the username.
     *
     * @param username the normalized username
     */
    public void setUsername(String username) { this.username = username; }
    /** {@return the password hash, or {@code null} for an unclaimed account} */
    public String getPasswordHash() { return passwordHash; }
    /**
     * Sets the password hash.
     *
     * @param passwordHash the password hash, or {@code null} for an unclaimed account
     */
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
}
