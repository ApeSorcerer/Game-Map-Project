package com.softwareProject.game_map.application.ports;

import com.softwareProject.game_map.domain.model.PasswordHash;

/** Turns passwords into slow, salted one-way hashes and checks passwords against them. */
public interface PasswordHasher {

    /**
     * Hashes a password with a new salt.
     *
     * @param password the password to hash
     * @return the hash, which is safe to store
     */
    PasswordHash hash(String password);

    /**
     * Checks a password against a stored hash.
     *
     * @param password the password to check
     * @param hash     the stored hash
     * @return {@code true} if the password is the one the hash was made from
     */
    boolean matches(String password, PasswordHash hash);
}
