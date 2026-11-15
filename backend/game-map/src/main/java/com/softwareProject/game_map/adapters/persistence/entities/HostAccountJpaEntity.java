package com.softwareProject.game_map.adapters.persistence.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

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

    public HostAccountJpaEntity() {}
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
}
