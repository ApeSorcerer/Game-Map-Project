package com.softwareProject.game_map.adapters.persistence.mapper;

import com.softwareProject.game_map.adapters.persistence.entities.PlayerJpaEntity;
import com.softwareProject.game_map.adapters.persistence.entities.RoomJpaEntity;
import com.softwareProject.game_map.adapters.persistence.entities.TeamJpaEntity;
import com.softwareProject.game_map.domain.model.*;
import com.softwareProject.game_map.adapters.persistence.entities.GameSettingsJpaEmbeddable;
import org.springframework.stereotype.Component;
import java.util.*;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class RoomPersistenceMapper {

    private final ObjectMapper objectMapper;

    public RoomPersistenceMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public RoomJpaEntity toEntity(Room room) {
        RoomJpaEntity entity = new RoomJpaEntity();
        entity.setRoomCode(room.getRoomCode());
        entity.setStatus(room.getStatus());
        entity.setHostPlayerId(room.getHost().getId().value());
        entity.setSettings(toEntity(room.getSettings()));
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

        return Room.restore(
                host,
                new RoomCode(entity.getRoomCode()),
                players,
                teams,
                toDomain(entity.getSettings()),
                entity.getStatus() == null ? GameStatus.LOBBY : entity.getStatus()
        );
    }

    private GameSettingsJpaEmbeddable toEntity(GameSettings s) {
        if (s == null) return null;
        GameSettingsJpaEmbeddable e = new GameSettingsJpaEmbeddable();
        e.setLocationVisibility(s.getLocationVisibility()); e.setLocationAccuracy(s.getLocationAccuracy().meters());
        e.setPlayerLimit(s.getPlayerLimit()); e.setPlayersChooseTeams(s.isPlayersChooseTeams());
        e.setTeamSize(s.getTeamSize()); e.setLetPlayersJoinMidgame(s.isLetPlayersJoinMidgame());
        e.setTeamVisibilityCustomized(s.isTeamVisibilityCustomized());
        e.setTeamVisibilityJson(teamVisibilityToJson(s.getTeamVisibility()));
        e.setAllowPowerups(s.isAllowPowerups()); e.setPowerupsAllowed(s.getAllowedPowerups());
        e.setUavCooldownSeconds(s.getUAV_cooldown_seconds()); e.setUavDurationSeconds(s.getUAV_duration_seconds());
        e.setUavRadiusMeters(s.getUAV_radius_meters());
        e.setBoundaryJson(boundaryToJson(s.getBoundary())); //saves boundary as JSON
        return e;
    }

    private GameSettings toDomain(GameSettingsJpaEmbeddable e) {
        if (e == null) return null;
        GameSettings s = new GameSettings();
        s.setLocationVisibility(e.getLocationVisibility()); s.setLocationAccuracy(new LocationAccuracy(e.getLocationAccuracy()));
        s.setPlayerLimit(e.getPlayerLimit()); s.setPlayersChooseTeams(e.isPlayersChooseTeams());
        s.setTeamSize(e.getTeamSize()); s.setLetPlayersJoinMidgame(e.isLetPlayersJoinMidgame());
        s.setTeamVisibilityCustomized(e.isTeamVisibilityCustomized());
        s.setTeamVisibility(teamVisibilityFromJson(e.getTeamVisibilityJson()));
        s.setAllowPowerups(e.isAllowPowerups()); s.setAllowedPowerups(e.getPowerupsAllowed());
        s.setUAV_cooldown_seconds(e.getUavCooldownSeconds()); s.setUAV_duration_seconds(e.getUavDurationSeconds());
        s.setUAV_radius_meters(e.getUavRadiusMeters());
        s.setBoundary(boundaryFromJson(e.getBoundaryJson())); // rebuilds boundary from JSON
        return s;
    }

    // keeps the type so it knows what to rebuild later
    private String boundaryToJson(GameBoundary boundary) {
        if (boundary == null) return null;
        try{ 
            return objectMapper.writerFor(GameBoundary.class).writeValueAsString(boundary);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Couldn't save game boundary", ex);
        }
    }

    private GameBoundary boundaryFromJson(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, GameBoundary.class);
        }catch (JacksonException ex) {
            throw new IllegalStateException("Could not load game boundary", ex);
        }
    }

    private String teamVisibilityToJson(Map<Long, Set<Long>> visibility) {
        try {
            return objectMapper.writeValueAsString(visibility);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Couldn't save team visibility", ex);
        }
    }

    private Map<Long, Set<Long>> teamVisibilityFromJson(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(json,
                    objectMapper.getTypeFactory().constructMapType(Map.class,
                            objectMapper.getTypeFactory().constructType(Long.class),
                            objectMapper.getTypeFactory().constructCollectionType(Set.class, Long.class)));
        } catch (JacksonException ex) {
            throw new IllegalStateException("Could not load team visibility", ex);
        }
    }
}
