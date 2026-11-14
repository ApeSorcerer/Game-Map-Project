package com.softwareProject.game_map.adapters.persistence.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "host_accounts", uniqueConstraints = @UniqueConstraint(name = "uk_host_accounts_username", columnNames = "username"))
public class HostAccountJpaEntity {

    // Assigned by the application (not generated): it is also the host's player id in their rooms.
    @Id
    private Long id;

    @Column(nullable = false, length = 24)
    private String username;

    public HostAccountJpaEntity() {}
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
}
