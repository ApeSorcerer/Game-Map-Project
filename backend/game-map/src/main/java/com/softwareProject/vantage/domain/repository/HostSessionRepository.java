package com.softwareProject.vantage.domain.repository;

import java.time.Instant;
import java.util.Optional;

import com.softwareProject.vantage.domain.model.HostSession;
import com.softwareProject.vantage.domain.model.PlayerId;

public interface HostSessionRepository {

    HostSession save(HostSession session);

    Optional<HostSession> findByTokenHash(String tokenHash);

    void deleteByTokenHash(String tokenHash);

    /** Drops the host's sessions that expired before {@code now}, so old sign-ins don't pile up. */
    void deleteExpired(PlayerId hostId, Instant now);
}
