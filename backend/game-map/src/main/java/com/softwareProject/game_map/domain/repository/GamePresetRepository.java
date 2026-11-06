
package com.softwareProject.game_map.domain.repository;

import java.util.List;
import java.util.Optional;

import com.softwareProject.game_map.domain.model.GamePreset;

public interface GamePresetRepository {

    GamePreset save(GamePreset preset);

    Optional<GamePreset> findById(Long id);

    List<GamePreset> findAll();

    List<GamePreset> findByHostId(String hostId);

    List<GamePreset> findDefaults();

    Optional<GamePreset> findDefaultByName(String name);

    void deleteById(Long id);
}
