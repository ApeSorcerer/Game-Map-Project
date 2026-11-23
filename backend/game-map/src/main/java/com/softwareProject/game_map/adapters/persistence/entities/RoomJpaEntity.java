package com.softwareProject.game_map.adapters.persistence.entities;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;
import com.softwareProject.game_map.domain.model.GameStatus;

@Entity
@Table(name = "game_rooms", uniqueConstraints = @UniqueConstraint(name = "uk_game_rooms_room_code", columnNames = "room_code"))
public class RoomJpaEntity {
    @Id
    @Column(name = "room_code", nullable = false, length = 6, unique = true)
    private String roomCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GameStatus status = GameStatus.LOBBY;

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

    // Read-only view of host_player_id: the foreign key to the host's account, which their presets share.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "host_player_id", insertable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_game_rooms_host"))
    private HostAccountJpaEntity host;

    /** Seed of the room's storm, null if the game has no storm. */
    @Column(name = "storm_seed")
    private Long stormSeed;

    /** When the room's storm started in epoch milliseconds, null if the game has no storm. */
    @Column(name = "storm_started_at")
    private Long stormStartedAt;

    public RoomJpaEntity() {}
    public String getId() { return roomCode; }
    public String getRoomCode() { return roomCode; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }
    public GameStatus getStatus() { return status; }
    public void setStatus(GameStatus status) { this.status = status; }
    public GameSettingsJpaEmbeddable getSettings() { return settings; }
    public void setSettings(GameSettingsJpaEmbeddable settings) { this.settings = settings; }
    public List<PlayerJpaEntity> getPlayers() { return players; }
    public List<TeamJpaEntity> getTeams() { return teams; }
    public long getHostPlayerId() { return hostPlayerId; }
    public void setHostPlayerId(long hostPlayerId) { this.hostPlayerId = hostPlayerId; }
    public Long getStormSeed() { return stormSeed; }
    public void setStormSeed(Long stormSeed) { this.stormSeed = stormSeed; }
    public Long getStormStartedAt() { return stormStartedAt; }
    public void setStormStartedAt(Long stormStartedAt) { this.stormStartedAt = stormStartedAt; }
}
