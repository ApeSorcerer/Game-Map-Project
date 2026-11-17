
package com.softwareProject.game_map.adapters.persistence.mapper;

import org.springframework.stereotype.Component;

import com.softwareProject.game_map.adapters.persistence.entities.GamePresetJpaEntity;
import com.softwareProject.game_map.domain.model.GamePreset;
import com.softwareProject.game_map.domain.model.PlayerId;

@Component
public class GamePresetPersistenceMapper {

    private final GameSettingsPersistenceMapper settingsMapper;

    public GamePresetPersistenceMapper(GameSettingsPersistenceMapper settingsMapper) {
        this.settingsMapper = settingsMapper;
    }

    public GamePresetJpaEntity toEntity(GamePreset preset) {
        GamePresetJpaEntity entity = new GamePresetJpaEntity();
        entity.setId(preset.getId());
        entity.setName(preset.getName());
        entity.setHostId(preset.hasOwner() ? preset.getHostId().value() : null);
        entity.setSettings(settingsMapper.toEmbeddable(preset.getSettings()));
        return entity;
    }

    public GamePreset toDomain(GamePresetJpaEntity entity) {
        return new GamePreset(
                entity.getId(),
                entity.getName(),
                entity.getHostId() == null ? null : new PlayerId(entity.getHostId()),
                settingsMapper.toDomain(entity.getSettings())
        );
    }
}
