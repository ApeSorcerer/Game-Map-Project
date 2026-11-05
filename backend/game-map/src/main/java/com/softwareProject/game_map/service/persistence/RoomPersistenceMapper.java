package com.softwareProject.game_map.service.persistence;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.softwareProject.game_map.model.Player;
import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.model.RoomCode;
import com.softwareProject.game_map.model.Team;

@Component
public class RoomPersistenceMapper {

    private final GameSettingsPersistenceMapper settingsMapper;

    public RoomPersistenceMapper(GameSettingsPersistenceMapper settingsMapper) {
        this.settingsMapper = settingsMapper;
    }

    public RoomJpaEntity toEntity(Room room) {
        RoomJpaEntity entity = new RoomJpaEntity();
        entity.setRoomCode(room.getRoomCode());
        entity.setStarted(room.isStarted());
        entity.setHostPlayerId(room.getHost().getId());
        entity.setSettings(settingsMapper.toEmbeddable(room.getSettings()));
        for (Player player : room.getPlayers()) {
            PlayerJpaEntity child = new PlayerJpaEntity();
            child.setPlayerId(player.getId()); child.setName(player.getName()); child.setRole(player.getRole()); child.setTeamId(player.getTeamId()); child.setRoom(entity);
            entity.getPlayers().add(child);
        }
        for (Team team : room.getTeams().values()) {
            TeamJpaEntity child = new TeamJpaEntity();
            child.setTeamId(team.getId()); child.setName(team.getName()); child.setRoom(entity);
            entity.getTeams().add(child);
        }
        return entity;
    }

    public Room toDomain(RoomJpaEntity entity) {
        List<Player> players = entity.getPlayers().stream().map(p -> {
            Player player = new Player(p.getPlayerId(), p.getName());
            player.setRole(p.getRole());
            player.restoreTeamId(p.getTeamId());
            return player;
        }).toList();
        Player host = players.stream().filter(p -> p.getId() == entity.getHostPlayerId()).findFirst()
                .orElseThrow(() -> new IllegalStateException("Persisted room host is missing"));
        Map<Long, Team> teams = new HashMap<>();
        entity.getTeams().forEach(t -> teams.put(t.getTeamId(), new Team(t.getTeamId(), t.getName())));
        return Room.restore(host, new RoomCode(entity.getRoomCode()), players, teams,
                settingsMapper.toDomain(entity.getSettings()), entity.isStarted());
    }
}
