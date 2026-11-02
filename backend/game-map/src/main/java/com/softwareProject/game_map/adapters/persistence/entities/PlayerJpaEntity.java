package com.softwareProject.game_map.adapters.persistence.entities;

import jakarta.persistence.*;
import com.softwareProject.game_map.domain.model.PlayerRole;

@Entity @Table(name = "room_players")
public class PlayerJpaEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long persistenceId;
    @Column(name = "player_id", nullable = false) private long playerId;
    @Column(nullable = false, length = 24) private String name;
    @Enumerated(EnumType.STRING) private PlayerRole role;
    @Column(name = "team_id", nullable = false) private long teamId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "room_id", nullable = false) private RoomJpaEntity room;
    protected PlayerJpaEntity() {}
    public long getPlayerId() { return playerId; }
    public void setPlayerId(long v) { playerId = v; }
    public String getName() { return name; }
    public void setName(String v) { name = v; }
    public PlayerRole getRole() { return role; }
    public void setRole(PlayerRole v) { role = v; }
    public long getTeamId() { return teamId; }
    public void setTeamId(long v) { teamId = v; }
    public RoomJpaEntity getRoom() { return room; }
    public void setRoom(RoomJpaEntity v) { room = v; }
}
