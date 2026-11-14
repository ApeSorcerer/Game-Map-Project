
package com.softwareProject.game_map.adapters.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.softwareProject.game_map.adapters.persistence.entities.GamePresetJpaEntity;

public interface SpringDataGamePresetRepository
        extends JpaRepository<GamePresetJpaEntity, Long> {

    List<GamePresetJpaEntity> findByHostId(Long hostId);

    List<GamePresetJpaEntity> findByHostIdIsNull();

    Optional<GamePresetJpaEntity> findByHostIdIsNullAndName(String name);
}
