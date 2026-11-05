
package com.softwareProject.game_map.service.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataGamePresetRepository
        extends JpaRepository<GamePresetJpaEntity, Long> {

    List<GamePresetJpaEntity> findByHostId(String hostId);

    List<GamePresetJpaEntity> findByHostIdIsNull();

    Optional<GamePresetJpaEntity> findByHostIdIsNullAndName(String name);
}
