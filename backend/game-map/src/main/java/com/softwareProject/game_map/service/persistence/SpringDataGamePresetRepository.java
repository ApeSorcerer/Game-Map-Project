
package com.softwareProject.game_map.service.persistence;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataGamePresetRepository
        extends JpaRepository<GamePresetJpaEntity, Long> {

    List<GamePresetJpaEntity> findByHostId(String hostId);

    List<GamePresetJpaEntity> findByHostIdIsNull();

    boolean existsByHostIdIsNullAndName(String name);
}
