package com.softwareProject.game_map.adapters.persistence;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.softwareProject.game_map.adapters.persistence.entities.HostAccountJpaEntity;

/**
 * Spring Data repository for {@link HostAccountJpaEntity} rows. Queries are derived from the method names.
 */
public interface SpringDataHostAccountRepository extends JpaRepository<HostAccountJpaEntity, Long> {

    /**
     * Finds the account with the given username.
     *
     * @param username the normalized username
     * @return the row, or empty if no account has that username
     */
    Optional<HostAccountJpaEntity> findByUsername(String username);
}
