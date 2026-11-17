package com.softwareProject.game_map.adapters.persistence.mapper;

import com.softwareProject.game_map.adapters.persistence.entities.PlayerJpaEntity;
import com.softwareProject.game_map.adapters.persistence.entities.RoomJpaEntity;
import com.softwareProject.game_map.adapters.persistence.entities.TeamJpaEntity;
import com.softwareProject.game_map.domain.model.*;
import org.springframework.stereotype.Component;
import java.util.*;


@Component
public class RoomPersistenceMapper {

    private final GameSettingsPersistenceMapper settingsMapper;

    public RoomPersistenceMapper(GameSettingsPersistenceMapper settingsMapper) {
        this.settingsMapper = settingsMapper;
    }

    public RoomJpaEntity toEntity(Room room) {
        RoomJpaEntity entity = new RoomJpaEntity();
        entity.setRoomCode(room.getRoomCode());
        entity.setStatus(room.getStatus());
        entity.setHostPlayerId(room.getHost().getId().value());
        entity.setStormSeed(room.stormSeed());
        entity.setStormStartedAt(room.stormStartedAt());
        entity.setSettings(settingsMapper.toEmbeddable(room.getSettings()));
        for (Player player : room.getPlayers()) {
            PlayerJpaEntity child = new PlayerJpaEntity();
            child.setPlayerId(player.getId().value()); child.setName(player.getName()); child.setRole(player.getRole()); child.setTeamId(player.getTeamId().value()); child.setRoom(entity);
            entity.getPlayers().add(child);
        }
        for (Team team : room.getTeams().values()) {
            TeamJpaEntity child = new TeamJpaEntity();
            child.setTeamId(team.getId().value()); child.setName(team.getName()); child.setRoom(entity);
            entity.getTeams().add(child);
        }
        return entity;
    }

    public Room toDomain(RoomJpaEntity entity) {
        List<Player> players = entity.getPlayers().stream()
                .map(p -> Player.reconstitute(
                        new PlayerId(p.getPlayerId()),
                        p.getName(),
                        p.getRole(),
                        new TeamId(p.getTeamId())
                )).toList();

        Player host = players.stream()
                .filter(p -> p.getId().value() == entity.getHostPlayerId())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Persisted room host is missing"));

        Map<TeamId, Team> teams = new HashMap<>();

        entity.getTeams().forEach(t -> {
            TeamId teamId = new TeamId(t.getTeamId());
            teams.put(teamId, new Team(teamId, t.getName()));
        });

        Room room = Room.restore(
                host,
                new RoomCode(entity.getRoomCode()),
                players,
                teams,
                settingsMapper.toDomain(entity.getSettings()),
                entity.getStatus() == null ? GameStatus.LOBBY : entity.getStatus()
        );
        room.restoreStorm(entity.getStormSeed(), entity.getStormStartedAt());
        return room;
    }
}
