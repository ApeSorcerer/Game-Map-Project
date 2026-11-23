
package com.softwareProject.vantage.domain.repository;

import java.util.List;
import java.util.Optional;

import com.softwareProject.vantage.domain.model.GamePreset;
import com.softwareProject.vantage.domain.model.PlayerId;

public interface GamePresetRepository {

    GamePreset save(GamePreset preset);

    Optional<GamePreset> findById(Long id);

    List<GamePreset> findAll();

    List<GamePreset> findByHostId(PlayerId hostId);

    List<GamePreset> findDefaults();

    Optional<GamePreset> findDefaultByName(String name);

    void deleteById(Long id);
}
