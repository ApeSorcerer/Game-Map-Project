package com.softwareProject.game_map.adapters.persistence.entities;

import jakarta.persistence.*;

@Entity @Table(name = "room_teams")
public class TeamJpaEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long persistenceId;
    @Column(name = "team_id", nullable = false) private long teamId;
    @Column(nullable = false) private String name;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "room_id", nullable = false) private RoomJpaEntity room;
    protected TeamJpaEntity() {}
    public long getTeamId() { return teamId; }
    public void setTeamId(long v) { teamId = v; }
    public String getName() { return name; }
    public void setName(String v) { name = v; }
    public RoomJpaEntity getRoom() { return room; }
    public void setRoom(RoomJpaEntity v) { room = v; }
}
