package com.softwareProject.vantage.adapters.persistence.mapper;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.softwareProject.vantage.adapters.persistence.entities.GameSettingsJpaEmbeddable;
import com.softwareProject.vantage.domain.model.GameBoundary;
import com.softwareProject.vantage.domain.model.GameSettings;
import com.softwareProject.vantage.domain.model.LocationAccuracy;
import com.softwareProject.vantage.domain.model.TeamPowerupSettings;
import com.softwareProject.vantage.domain.model.storm.StormPace;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Maps the {@link GameSettings} value object to and from its persistence form.
 * Shared by every aggregate that embeds game settings (rooms, presets).
 */
@Component
public class GameSettingsPersistenceMapper {

    private final ObjectMapper objectMapper;

    public GameSettingsPersistenceMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** Converts game settings to the embeddable persistence representation. */
    public GameSettingsJpaEmbeddable toEmbeddable(GameSettings settings) {
        if (settings == null) return null;
        GameSettingsJpaEmbeddable embeddable = new GameSettingsJpaEmbeddable();
        embeddable.setLocationVisibility(settings.getLocationVisibility());
        embeddable.setLocationAccuracy(settings.getLocationAccuracy().meters());
        embeddable.setPlayerLimit(settings.getPlayerLimit());
        embeddable.setPlayersChooseTeams(settings.isPlayersChooseTeams());
        embeddable.setTeamSize(settings.getTeamSize());
        embeddable.setTeamVisibilityCustomized(settings.isTeamVisibilityCustomized());
        embeddable.setTeamVisibilityJson(teamVisibilityToJson(settings.getTeamVisibility()));
        embeddable.setLetPlayersJoinMidgame(settings.isLetPlayersJoinMidgame());
        embeddable.setAllowPowerups(settings.isAllowPowerups());
        embeddable.setPowerupsAllowed(settings.getAllowedPowerups());
        embeddable.setUavCooldownSeconds(settings.getUAV_cooldown_seconds());
        embeddable.setUavDurationSeconds(settings.getUAV_duration_seconds());
        embeddable.setSeekAndDestroyCooldownSeconds(settings.getSeekAndDestroy_cooldown_seconds());
        embeddable.setSeekAndDestroyDurationSeconds(settings.getSeekAndDestroy_duration_seconds());
        embeddable.setTeamPowerupSettingsJson(teamPowerupSettingsToJson(settings.getTeamPowerupSettings()));
        embeddable.setBoundaryJson(boundaryToJson(settings.getBoundary()));
        embeddable.setStormEnabled(settings.isStormEnabled());
        embeddable.setStormPace(settings.getStormPace() == null ? null : settings.getStormPace().name());
        embeddable.setStormPhases(settings.getStormPhases());
        embeddable.setStormFinalRadiusMeters(settings.getStormFinalRadiusMeters());
        return embeddable;
    }

    /** Rebuilds game settings from their embeddable persistence representation. */
    public GameSettings toDomain(GameSettingsJpaEmbeddable embeddable) {
        if (embeddable == null) return null;
        GameSettings settings = new GameSettings();
        settings.setLocationVisibility(embeddable.getLocationVisibility());
        settings.setLocationAccuracy(new LocationAccuracy(embeddable.getLocationAccuracy()));
        settings.setPlayerLimit(embeddable.getPlayerLimit());
        settings.setPlayersChooseTeams(embeddable.isPlayersChooseTeams());
        settings.setTeamSize(embeddable.getTeamSize());
        settings.setTeamVisibilityCustomized(embeddable.isTeamVisibilityCustomized());
        settings.setTeamVisibility(teamVisibilityFromJson(embeddable.getTeamVisibilityJson()));
        settings.setLetPlayersJoinMidgame(embeddable.isLetPlayersJoinMidgame());
        settings.setAllowPowerups(embeddable.isAllowPowerups());
        settings.setAllowedPowerups(embeddable.getPowerupsAllowed());
        settings.setUAV_cooldown_seconds(embeddable.getUavCooldownSeconds());
        settings.setUAV_duration_seconds(embeddable.getUavDurationSeconds());
        // rows written before Seek and Destroy existed have no value; fall back to the domain defaults
        GameSettings defaults = new GameSettings();
        settings.setSeekAndDestroy_cooldown_seconds(embeddable.getSeekAndDestroyCooldownSeconds() == null
                ? defaults.getSeekAndDestroy_cooldown_seconds() : embeddable.getSeekAndDestroyCooldownSeconds());
        settings.setSeekAndDestroy_duration_seconds(embeddable.getSeekAndDestroyDurationSeconds() == null
                ? defaults.getSeekAndDestroy_duration_seconds() : embeddable.getSeekAndDestroyDurationSeconds());
        settings.setTeamPowerupSettings(teamPowerupSettingsFromJson(embeddable.getTeamPowerupSettingsJson()));
        settings.setBoundary(boundaryFromJson(embeddable.getBoundaryJson()));
        if (embeddable.getStormEnabled() != null) settings.setStormEnabled(embeddable.getStormEnabled());
        if (embeddable.getStormPhases() != null) settings.setStormPhases(embeddable.getStormPhases());
        if (embeddable.getStormFinalRadiusMeters() != null) settings.setStormFinalRadiusMeters(embeddable.getStormFinalRadiusMeters());
        settings.setStormPace(stormPaceOf(embeddable.getStormPace()));
        return settings;
    }

    /** Returns the saved pace, or NORMAL if it is missing or unknown. */
    private static StormPace stormPaceOf(String name) {
        for (StormPace pace : StormPace.values()) {
            if (pace.name().equals(name)) return pace;
        }
        return StormPace.NORMAL;
    }

    /** Serializes team-specific power-up settings for storage. */
    private String teamPowerupSettingsToJson(Map<Long, TeamPowerupSettings> teamSettings) {
        try {
            return objectMapper.writeValueAsString(teamSettings);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Couldn't save team powerup settings", ex);
        }
    }

    /** Reads team-specific power-up settings from storage. */
    private Map<Long, TeamPowerupSettings> teamPowerupSettingsFromJson(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            var type = objectMapper.getTypeFactory().constructMapType(HashMap.class, Long.class, TeamPowerupSettings.class);
            return objectMapper.readValue(json, type);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Couldn't read team powerup settings", ex);
        }
    }

    /** Serializes customized team visibility for storage. */
    private String teamVisibilityToJson(Map<Long, Set<Long>> visibility) {
        try {
            return objectMapper.writeValueAsString(visibility);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Couldn't save team visibility", ex);
        }
    }

    /** Reads customized team visibility from storage. */
    private Map<Long, Set<Long>> teamVisibilityFromJson(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            var types = objectMapper.getTypeFactory();
            var setType = types.constructCollectionType(Set.class, Long.class);
            var mapType = types.constructMapType(HashMap.class, types.constructType(Long.class), setType);
            return objectMapper.readValue(json, mapType);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Couldn't read team visibility", ex);
        }
    }

    /** Serializes a game boundary for storage. */
    private String boundaryToJson(GameBoundary boundary) {
        if (boundary == null) return null;
        try {
            return objectMapper.writerFor(GameBoundary.class).writeValueAsString(boundary);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Couldn't save game boundary", ex);
        }
    }

    /** Reads a game boundary from storage. */
    private GameBoundary boundaryFromJson(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, GameBoundary.class);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Could not load game boundary", ex);
        }
    }
}
