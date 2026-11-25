package com.softwareProject.vantage.adapters.persistence;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;

import com.softwareProject.vantage.adapters.persistence.entities.HostSessionJpaEntity;

/**
 * Spring Data repository for {@link HostSessionJpaEntity} rows, keyed by token hash. Queries are derived from the
 * method names.
 */
public interface SpringDataHostSessionRepository extends JpaRepository<HostSessionJpaEntity, String> {

    /**
     * Deletes a host's sessions that expire at or before {@code now}.
     *
     * @param hostId the host whose sessions to clear
     * @param now    the current time
     */
    void deleteByHostIdAndExpiresAtLessThanEqual(Long hostId, Instant now);
}
