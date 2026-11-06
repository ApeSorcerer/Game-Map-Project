package com.softwareProject.game_map.adapters.persistence.entities;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "game_rooms", uniqueConstraints = @UniqueConstraint(name = "uk_game_rooms_room_code", columnNames = "room_code"))
public class RoomJpaEntity {
    @Id
    @Column(name = "room_code", nullable = false, length = 6, unique = true)
    private String roomCode;

    @Column(nullable = false)
    private boolean started;

    @Embedded
    @AssociationOverride(
        name = "powerupsAllowed",
        joinTable = @JoinTable(name = "room_allowed_powerups", joinColumns = @JoinColumn(name = "room_id"))
    )
    private GameSettingsJpaEmbeddable settings;

    @OneToMany(mappedBy = "room", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PlayerJpaEntity> players = new ArrayList<>();

    @OneToMany(mappedBy = "room", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TeamJpaEntity> teams = new ArrayList<>();

    @Column(name = "host_player_id", nullable = false)
    private long hostPlayerId;

    public RoomJpaEntity() {}
    public String getId() { return roomCode; }
    public String getRoomCode() { return roomCode; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }
    public boolean isStarted() { return started; }
    public void setStarted(boolean started) { this.started = started; }
    public GameSettingsJpaEmbeddable getSettings() { return settings; }
    public void setSettings(GameSettingsJpaEmbeddable settings) { this.settings = settings; }
    public List<PlayerJpaEntity> getPlayers() { return players; }
    public List<TeamJpaEntity> getTeams() { return teams; }
    public long getHostPlayerId() { return hostPlayerId; }
    public void setHostPlayerId(long hostPlayerId) { this.hostPlayerId = hostPlayerId; }
}
