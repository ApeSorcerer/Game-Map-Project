package com.softwareProject.vantage.domain.repository;

import java.util.Optional;

import com.softwareProject.vantage.application.exceptions.UsernameTakenException;
import com.softwareProject.vantage.domain.model.HostAccount;
import com.softwareProject.vantage.domain.model.PlayerId;

/**
 * Stores host accounts. Usernames are unique and are always looked up in their
 * {@linkplain HostAccount#normalizeUsername(String) normalized} form.
 */
public interface HostAccountRepository {

    /**
     * Saves an account, creating it or replacing the stored one with the same id.
     *
     * @param account the account to save
     * @return the saved account
     * @throws UsernameTakenException if another account already has
     *         the username
     */
    HostAccount save(HostAccount account);

    /**
     * Finds an account by username.
     *
     * @param username the normalized username
     * @return the account, or empty if no account has that username
     */
    Optional<HostAccount> findByUsername(String username);

    /**
     * Finds an account by id.
     *
     * @param id the host's id
     * @return the account, or empty if there is none with that id
     */
    Optional<HostAccount> findById(PlayerId id);

    /**
     * Tells whether an account already uses an id.
     *
     * @param id the id to check
     * @return {@code true} if an account has that id
     */
    boolean existsById(PlayerId id);
}
