package com.softwareProject.vantage.adapters.persistence;

import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.softwareProject.vantage.adapters.persistence.mapper.HostSessionPersistenceMapper;
import com.softwareProject.vantage.domain.model.HostSession;
import com.softwareProject.vantage.domain.model.PlayerId;
import com.softwareProject.vantage.domain.repository.HostSessionRepository;

/**
 * {@link HostSessionRepository} backed by JPA. A session's token hash is its primary key.
 */
@Repository
public class JpaHostSessionRepository implements HostSessionRepository {

    private final SpringDataHostSessionRepository jpaRepository;
    private final HostSessionPersistenceMapper mapper;

    /**
     * Creates the repository.
     *
     * @param jpaRepository the Spring Data repository for session rows
     * @param mapper        converts between sessions and their rows
     */
    public JpaHostSessionRepository(SpringDataHostSessionRepository jpaRepository,
                                    HostSessionPersistenceMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public HostSession save(HostSession session) {
        return mapper.toDomain(jpaRepository.save(mapper.toEntity(session)));
    }

    @Override
    public Optional<HostSession> findByTokenHash(String tokenHash) {
        return jpaRepository.findById(tokenHash).map(mapper::toDomain);
    }

    @Override
    public void deleteByTokenHash(String tokenHash) {
        jpaRepository.deleteById(tokenHash);
    }

    @Override
    public void deleteExpired(PlayerId hostId, Instant now) {
        jpaRepository.deleteByHostIdAndExpiresAtLessThanEqual(hostId.value(), now);
    }
}
