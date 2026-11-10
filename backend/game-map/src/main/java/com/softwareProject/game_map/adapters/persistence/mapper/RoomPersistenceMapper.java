package com.softwareProject.game_map.adapters.persistence.mapper;

import com.softwareProject.game_map.adapters.persistence.entities.PlayerJpaEntity;
import com.softwareProject.game_map.adapters.persistence.entities.RoomJpaEntity;
import com.softwareProject.game_map.adapters.persistence.entities.TeamJpaEntity;
import com.softwareProject.game_map.domain.model.*;
import com.softwareProject.game_map.domain.model.storm.StormPace;
import com.softwareProject.game_map.adapters.persistence.entities.GameSettingsJpaEmbeddable;
import org.springframework.stereotype.Component;
import java.util.*;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class RoomPersistenceMapper {
    // a fresh default copy supplies values for storm columns that are null in rows saved before storm mode
    private static final GameSettings DEFAULTS = new GameSettings();

    private final ObjectMapper objectMapper;

    public RoomPersistenceMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public RoomJpaEntity toEntity(Room room) {
        RoomJpaEntity entity = new RoomJpaEntity();
        entity.setRoomCode(room.getRoomCode());
        entity.setStatus(room.getStatus());
        entity.setHostPlayerId(room.getHost().getId().value());
        entity.setStormSeed(room.getStormSeed());
        entity.setStormStartedAt(room.getStormStartedAt());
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
                entity.getStatus() == null ? GameStatus.LOBBY : entity.getStatus(),
                entity.getStormSeed(),
                entity.getStormStartedAt()
        );
    }

    private GameSettingsJpaEmbeddable toEntity(GameSettings s) {
        if (s == null) return null;
        GameSettingsJpaEmbeddable e = new GameSettingsJpaEmbeddable();
        e.setLocationVisibility(s.getLocationVisibility()); e.setLocationAccuracy(s.getLocationAccuracy().meters());
        e.setPlayerLimit(s.getPlayerLimit()); e.setPlayersChooseTeams(s.isPlayersChooseTeams());
        e.setTeamSize(s.getTeamSize()); e.setLetPlayersJoinMidgame(s.isLetPlayersJoinMidgame());
        e.setAllowPowerups(s.isAllowPowerups()); e.setPowerupsAllowed(s.getAllowedPowerups());
        e.setUavCooldownSeconds(s.getUAV_cooldown_seconds()); e.setUavDurationSeconds(s.getUAV_duration_seconds());
        e.setSeekAndDestroyCooldownSeconds(s.getSeekAndDestroy_cooldown_seconds());
        e.setSeekAndDestroyDurationSeconds(s.getSeekAndDestroy_duration_seconds());
        e.setTeamPowerupSettingsJson(teamPowerupSettingsToJson(s.getTeamPowerupSettings()));
        e.setBoundaryJson(boundaryToJson(s.getBoundary())); //saves boundary as JSON
        e.setStormEnabled(s.isStormEnabled()); e.setStormPhases(s.getStormPhases());
        e.setStormPace(s.getStormPace().name()); e.setStormFinalRadiusMeters(s.getStormFinalRadiusMeters());
        return e;
    }

    private GameSettings toDomain(GameSettingsJpaEmbeddable e) {
        if (e == null) return null;
        GameSettings s = new GameSettings();
        s.setLocationVisibility(e.getLocationVisibility()); s.setLocationAccuracy(new LocationAccuracy(e.getLocationAccuracy()));
        s.setPlayerLimit(e.getPlayerLimit()); s.setPlayersChooseTeams(e.isPlayersChooseTeams());
        s.setTeamSize(e.getTeamSize()); s.setLetPlayersJoinMidgame(e.isLetPlayersJoinMidgame());
        s.setAllowPowerups(e.isAllowPowerups()); s.setAllowedPowerups(e.getPowerupsAllowed());
        s.setUAV_cooldown_seconds(e.getUavCooldownSeconds()); s.setUAV_duration_seconds(e.getUavDurationSeconds());
        s.setSeekAndDestroy_cooldown_seconds(e.getSeekAndDestroyCooldownSeconds() == null ? 300 : e.getSeekAndDestroyCooldownSeconds());
        s.setSeekAndDestroy_duration_seconds(e.getSeekAndDestroyDurationSeconds() == null ? 30 : e.getSeekAndDestroyDurationSeconds());
        s.setTeamPowerupSettings(teamPowerupSettingsFromJson(e.getTeamPowerupSettingsJson()));
        s.setBoundary(boundaryFromJson(e.getBoundaryJson())); // rebuilds boundary from JSON
        s.setStormEnabled(or(e.getStormEnabled(), DEFAULTS.isStormEnabled()));
        s.setStormPhases(or(e.getStormPhases(), DEFAULTS.getStormPhases()));
        s.setStormPace(paceOf(e.getStormPace()));
        s.setStormFinalRadiusMeters(or(e.getStormFinalRadiusMeters(), DEFAULTS.getStormFinalRadiusMeters()));
        return s;
    }

    private static <T> T or(T value, T fallback) {
        return value == null ? fallback : value;
    }

    // null (rows from before paces) or a name this version doesn't know: the default
    private static StormPace paceOf(String name) {
        if (name == null) return DEFAULTS.getStormPace();
        try {
            return StormPace.valueOf(name);
        } catch (IllegalArgumentException unknown) {
            return DEFAULTS.getStormPace();
        }
    }

    private String teamPowerupSettingsToJson(Map<Long, TeamPowerupSettings> settings) {
        try {
            return objectMapper.writeValueAsString(settings);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Couldn't save team powerup settings", ex);
        }
    }

    private Map<Long, TeamPowerupSettings> teamPowerupSettingsFromJson(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            var type = objectMapper.getTypeFactory().constructMapType(HashMap.class, Long.class, TeamPowerupSettings.class);
            return objectMapper.readValue(json, type);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Couldn't read team powerup settings", ex);
        }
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
}
