package com.softwareProject.game_map.adapters.persistence.mapper;

import org.springframework.stereotype.Component;

import com.softwareProject.game_map.adapters.persistence.entities.GameSettingsJpaEmbeddable;
import com.softwareProject.game_map.domain.model.GameBoundary;
import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.LocationAccuracy;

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

    public GameSettingsJpaEmbeddable toEmbeddable(GameSettings settings) {
        if (settings == null) return null;
        GameSettingsJpaEmbeddable embeddable = new GameSettingsJpaEmbeddable();
        embeddable.setLocationVisibility(settings.getLocationVisibility());
        embeddable.setLocationAccuracy(settings.getLocationAccuracy().meters());
        embeddable.setPlayerLimit(settings.getPlayerLimit());
        embeddable.setPlayersChooseTeams(settings.isPlayersChooseTeams());
        embeddable.setTeamSize(settings.getTeamSize());
        embeddable.setLetPlayersJoinMidgame(settings.isLetPlayersJoinMidgame());
        embeddable.setAllowPowerups(settings.isAllowPowerups());
        embeddable.setPowerupsAllowed(settings.getAllowedPowerups());
        embeddable.setUavCooldownSeconds(settings.getUAV_cooldown_seconds());
        embeddable.setUavDurationSeconds(settings.getUAV_duration_seconds());
        embeddable.setUavRadiusMeters(settings.getUAV_radius_meters());
        embeddable.setBoundaryJson(boundaryToJson(settings.getBoundary()));
        return embeddable;
    }

    public GameSettings toDomain(GameSettingsJpaEmbeddable embeddable) {
        if (embeddable == null) return null;
        GameSettings settings = new GameSettings();
        settings.setLocationVisibility(embeddable.getLocationVisibility());
        settings.setLocationAccuracy(new LocationAccuracy(embeddable.getLocationAccuracy()));
        settings.setPlayerLimit(embeddable.getPlayerLimit());
        settings.setPlayersChooseTeams(embeddable.isPlayersChooseTeams());
        settings.setTeamSize(embeddable.getTeamSize());
        settings.setLetPlayersJoinMidgame(embeddable.isLetPlayersJoinMidgame());
        settings.setAllowPowerups(embeddable.isAllowPowerups());
        settings.setAllowedPowerups(embeddable.getPowerupsAllowed());
        settings.setUAV_cooldown_seconds(embeddable.getUavCooldownSeconds());
        settings.setUAV_duration_seconds(embeddable.getUavDurationSeconds());
        settings.setUAV_radius_meters(embeddable.getUavRadiusMeters());
        settings.setBoundary(boundaryFromJson(embeddable.getBoundaryJson()));
        return settings;
    }

    // Serialised via the GameBoundary type so the polymorphic subtype is kept for rebuilding.
    private String boundaryToJson(GameBoundary boundary) {
        if (boundary == null) return null;
        try {
            return objectMapper.writerFor(GameBoundary.class).writeValueAsString(boundary);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Couldn't save game boundary", ex);
        }
    }

    private GameBoundary boundaryFromJson(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, GameBoundary.class);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Could not load game boundary", ex);
        }
    }
}
