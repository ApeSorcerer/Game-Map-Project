
package com.softwareProject.game_map.adapters.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.softwareProject.game_map.adapters.persistence.entities.GamePresetJpaEntity;

/**
 * Spring Data repository for {@link GamePresetJpaEntity} rows. Queries are derived from the method names.
 */
public interface SpringDataGamePresetRepository
        extends JpaRepository<GamePresetJpaEntity, Long> {

    /**
     * Finds the presets a host owns.
     *
     * @param hostId the owning host's id
     * @return the host's preset rows
     */
    List<GamePresetJpaEntity> findByHostId(Long hostId);

    /**
     * Finds the default presets, which have no host.
     *
     * @return the default preset rows
     */
    List<GamePresetJpaEntity> findByHostIdIsNull();

    /**
     * Finds the default preset with the given name.
     *
     * @param name the default preset's name
     * @return the row, or empty if there is no default with that name
     */
    Optional<GamePresetJpaEntity> findByHostIdIsNullAndName(String name);
}
