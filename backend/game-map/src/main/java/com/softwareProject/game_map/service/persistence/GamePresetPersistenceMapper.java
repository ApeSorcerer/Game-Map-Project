
package com.softwareProject.game_map.service.persistence;

import org.springframework.stereotype.Component;

import com.softwareProject.game_map.model.GamePreset;
import com.softwareProject.game_map.model.GameSettings;

@Component
public class GamePresetPersistenceMapper {

    private final RoomPersistenceMapper settingsMapper;

    public GamePresetPersistenceMapper(RoomPersistenceMapper settingsMapper) {
        this.settingsMapper = settingsMapper;
    }

    public GamePresetJpaEntity toEntity(GamePreset preset) {
        GamePresetJpaEntity entity = new GamePresetJpaEntity();

        entity.setId(preset.getId());
        entity.setName(preset.getName());
        entity.setHostId(preset.getHostId());

        GameSettingsJpaEmbeddable roomSettings =
                settingsMapper.toEntity(preset.getSettings());

        GamePresetJpaEmbeddable presetSettings =
                new GamePresetJpaEmbeddable();

        copyToPresetSettings(roomSettings, presetSettings);

        entity.setSettings(presetSettings);
        return entity;
    }

    public GamePreset toDomain(GamePresetJpaEntity entity) {
        GameSettingsJpaEmbeddable roomSettings =
                new GameSettingsJpaEmbeddable();

        copyToRoomSettings(entity.getSettings(), roomSettings);

        GameSettings settings = settingsMapper.toDomain(roomSettings);

        return new GamePreset(
                entity.getId(),
                entity.getName(),
                entity.getHostId(),
                settings
        );
    }

    private void copyToPresetSettings(
            GameSettingsJpaEmbeddable source,
            GamePresetJpaEmbeddable target) {

        target.setLocationVisibility(source.getLocationVisibility());
        target.setLocationAccuracy(source.getLocationAccuracy());
        target.setPlayerLimit(source.getPlayerLimit());
        target.setPlayersChooseTeams(source.isPlayersChooseTeams());
        target.setTeamSize(source.getTeamSize());
        target.setLetPlayersJoinMidgame(source.isLetPlayersJoinMidgame());
        target.setAllowPowerups(source.isAllowPowerups());
        target.setBoundaryJson(source.getBoundaryJson());
        target.setUavCooldownSeconds(source.getUavCooldownSeconds());
        target.setUavDurationSeconds(source.getUavDurationSeconds());
        target.setUavRadiusMeters(source.getUavRadiusMeters());
        target.setPowerupsAllowed(source.getPowerupsAllowed());
    }

    private void copyToRoomSettings(
            GamePresetJpaEmbeddable source,
            GameSettingsJpaEmbeddable target) {

        target.setLocationVisibility(source.getLocationVisibility());
        target.setLocationAccuracy(source.getLocationAccuracy());
        target.setPlayerLimit(source.getPlayerLimit());
        target.setPlayersChooseTeams(source.isPlayersChooseTeams());
        target.setTeamSize(source.getTeamSize());
        target.setLetPlayersJoinMidgame(source.isLetPlayersJoinMidgame());
        target.setAllowPowerups(source.isAllowPowerups());
        target.setBoundaryJson(source.getBoundaryJson());
        target.setUavCooldownSeconds(source.getUavCooldownSeconds());
        target.setUavDurationSeconds(source.getUavDurationSeconds());
        target.setUavRadiusMeters(source.getUavRadiusMeters());
        target.setPowerupsAllowed(source.getPowerupsAllowed());
    }
}
