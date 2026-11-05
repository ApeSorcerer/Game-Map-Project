package com.softwareProject.game_map.service.persistence;

import com.softwareProject.game_map.model.*;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import java.util.*;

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
        entity.setStarted(room.isStarted());
        entity.setHostPlayerId(room.getHost().getId());
        entity.setStormSeed(room.getStormSeed());
        entity.setStormStartedAt(room.getStormStartedAt());
        entity.setSettings(toEntity(room.getSettings()));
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
                toDomain(entity.getSettings()), entity.isStarted(), entity.getStormSeed(), entity.getStormStartedAt());
    }

    private GameSettingsJpaEmbeddable toEntity(GameSettings s) {
        if (s == null) return null;
        GameSettingsJpaEmbeddable e = new GameSettingsJpaEmbeddable();
        e.setLocationVisibility(s.getLocationVisibility()); e.setLocationAccuracy(s.getLocationAccuracy());
        e.setPlayerLimit(s.getPlayerLimit()); e.setPlayersChooseTeams(s.isPlayersChooseTeams());
        e.setTeamSize(s.getTeamSize()); e.setLetPlayersJoinMidgame(s.isLetPlayersJoinMidgame());
        e.setAllowPowerups(s.isAllowPowerups()); e.setPowerupsAllowed(s.getAllowedPowerups());
        e.setUavCooldownSeconds(s.getUAV_cooldown_seconds()); e.setUavDurationSeconds(s.getUAV_duration_seconds());
        e.setUavRadiusMeters(s.getUAV_radius_meters());
        e.setBoundaryJson(s.getBoundary() == null ? null : objectMapper.writerFor(GameBoundary.class).writeValueAsString(s.getBoundary()));
        e.setStormEnabled(s.isStormEnabled()); e.setStormPhases(s.getStormPhases());
        e.setStormGraceSeconds(s.getStormGraceSeconds()); e.setStormHoldSeconds(s.getStormHoldSeconds());
        e.setStormShrinkSeconds(s.getStormShrinkSeconds()); e.setStormMovePauseSeconds(s.getStormMovePauseSeconds());
        e.setStormSpeedMps(s.getStormSpeedMps()); e.setStormFinalRadiusMeters(s.getStormFinalRadiusMeters());
        return e;
    }

    private GameSettings toDomain(GameSettingsJpaEmbeddable e) {
        if (e == null) return null;
        GameSettings s = new GameSettings();
        s.setLocationVisibility(e.getLocationVisibility()); s.setLocationAccuracy(e.getLocationAccuracy());
        s.setPlayerLimit(e.getPlayerLimit()); s.setPlayersChooseTeams(e.isPlayersChooseTeams());
        s.setTeamSize(e.getTeamSize()); s.setLetPlayersJoinMidgame(e.isLetPlayersJoinMidgame());
        s.setAllowPowerups(e.isAllowPowerups()); s.setAllowedPowerups(e.getPowerupsAllowed());
        s.setUAV_cooldown_seconds(e.getUavCooldownSeconds()); s.setUAV_duration_seconds(e.getUavDurationSeconds());
        s.setUAV_radius_meters(e.getUavRadiusMeters());
        s.setBoundary(e.getBoundaryJson() == null ? null : objectMapper.readValue(e.getBoundaryJson(), GameBoundary.class));
        s.setStormEnabled(or(e.getStormEnabled(), DEFAULTS.isStormEnabled()));
        s.setStormPhases(or(e.getStormPhases(), DEFAULTS.getStormPhases()));
        s.setStormGraceSeconds(or(e.getStormGraceSeconds(), DEFAULTS.getStormGraceSeconds()));
        s.setStormHoldSeconds(or(e.getStormHoldSeconds(), DEFAULTS.getStormHoldSeconds()));
        s.setStormShrinkSeconds(or(e.getStormShrinkSeconds(), DEFAULTS.getStormShrinkSeconds()));
        s.setStormMovePauseSeconds(or(e.getStormMovePauseSeconds(), DEFAULTS.getStormMovePauseSeconds()));
        s.setStormSpeedMps(or(e.getStormSpeedMps(), DEFAULTS.getStormSpeedMps()));
        s.setStormFinalRadiusMeters(or(e.getStormFinalRadiusMeters(), DEFAULTS.getStormFinalRadiusMeters()));
        return s;
    }

    private static <T> T or(T value, T fallback) {
        return value == null ? fallback : value;
    }
}
