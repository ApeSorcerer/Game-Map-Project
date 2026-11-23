package com.softwareProject.game_map.domain.repository;

import java.time.Instant;
import java.util.Optional;

import com.softwareProject.game_map.domain.model.HostSession;
import com.softwareProject.game_map.domain.model.PlayerId;

/**
 * Stores hosts' sign-in sessions, keyed by the hash of their token.
 */
public interface HostSessionRepository {

    /**
     * Saves a session.
     *
     * @param session the session to save
     * @return the saved session
     */
    HostSession save(HostSession session);

    /**
     * Finds the session for a token. Expired sessions are returned too; callers check the expiry.
     *
     * @param tokenHash the hash of the token the browser sent
     * @return the session, or empty if no session has that token
     */
    Optional<HostSession> findByTokenHash(String tokenHash);

    /**
     * Deletes the session for a token, signing that browser out.
     *
     * @param tokenHash the hash of the session's token
     */
    void deleteByTokenHash(String tokenHash);

    /**
     * Drops the host's sessions that have expired by {@code now}, so old sign-ins don't pile up.
     *
     * @param hostId the host whose sessions to clear
     * @param now    the current time
     */
    void deleteExpired(PlayerId hostId, Instant now);
}
