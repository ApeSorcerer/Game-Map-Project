
package com.softwareProject.game_map.adapters.persistence.mapper;

import org.springframework.stereotype.Component;

import com.softwareProject.game_map.adapters.persistence.entities.GamePresetJpaEntity;
import com.softwareProject.game_map.domain.model.GamePreset;
import com.softwareProject.game_map.domain.model.PlayerId;

/** Converts game presets between domain objects and persistence entities. */
@Component
public class GamePresetPersistenceMapper {

    private final GameSettingsPersistenceMapper settingsMapper;

    /**
     * Creates the mapper with the settings mapper used for preset settings.
     *
     * @param settingsMapper converts the presets' game settings
     */
    public GamePresetPersistenceMapper(GameSettingsPersistenceMapper settingsMapper) {
        this.settingsMapper = settingsMapper;
    }

    /**
     * Converts a domain preset to its persistence entity.
     *
     * @param preset the domain preset
     * @return the entity, with no host id if the preset is a default
     */
    public GamePresetJpaEntity toEntity(GamePreset preset) {
        GamePresetJpaEntity entity = new GamePresetJpaEntity();
        entity.setId(preset.getId());
        entity.setName(preset.getName());
        entity.setHostId(preset.hasOwner() ? preset.getHostId().value() : null);
        entity.setSettings(settingsMapper.toEmbeddable(preset.getSettings()));
        return entity;
    }

    /**
     * Rebuilds a domain preset from its persistence entity.
     *
     * @param entity the stored preset
     * @return the domain preset
     */
    public GamePreset toDomain(GamePresetJpaEntity entity) {
        return new GamePreset(
                entity.getId(),
                entity.getName(),
                entity.getHostId() == null ? null : new PlayerId(entity.getHostId()),
                settingsMapper.toDomain(entity.getSettings())
        );
    }
}
