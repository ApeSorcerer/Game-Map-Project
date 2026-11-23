
package com.softwareProject.game_map.adapters.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.softwareProject.game_map.adapters.persistence.entities.GamePresetJpaEntity;
import com.softwareProject.game_map.adapters.persistence.mapper.GamePresetPersistenceMapper;
import com.softwareProject.game_map.domain.model.GamePreset;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.repository.GamePresetRepository;

/**
 * {@link GamePresetRepository} backed by JPA. Default presets are stored with no host id.
 */
@Repository
public class JpaGamePresetRepository
        implements GamePresetRepository {

    private final SpringDataGamePresetRepository jpaRepository;
    private final GamePresetPersistenceMapper mapper;

    /**
     * Creates the repository.
     *
     * @param jpaRepository the Spring Data repository for preset rows
     * @param mapper        converts between presets and their rows
     */
    public JpaGamePresetRepository(
            SpringDataGamePresetRepository jpaRepository,
            GamePresetPersistenceMapper mapper) {

        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public GamePreset save(GamePreset preset) {

        GamePresetJpaEntity entity = mapper.toEntity(preset);

        GamePresetJpaEntity saved =
                jpaRepository.save(entity);

        return mapper.toDomain(saved);
    }

    @Override
    public Optional<GamePreset> findById(Long id) {

        return jpaRepository.findById(id)
                .map(mapper::toDomain);
    }

    @Override
    public List<GamePreset> findAll() {

        return jpaRepository.findAll()
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<GamePreset> findByHostId(PlayerId hostId) {

        return jpaRepository.findByHostId(hostId.value())
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<GamePreset> findDefaults() {

        return jpaRepository.findByHostIdIsNull()
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public Optional<GamePreset> findDefaultByName(String name) {

        return jpaRepository
                .findByHostIdIsNullAndName(name)
                .map(mapper::toDomain);
    }

    @Override
    public void deleteById(Long id) {

        jpaRepository.deleteById(id);
    }
}
