package com.softwareProject.game_map.application.ports;

/** Makes the unguessable tokens hosts sign in with, and the hashes they are stored under. */
public interface SessionTokenGenerator {

    /**
     * Makes a new random sign-in token.
     *
     * @return a new unguessable token
     */
    String newToken();

    /**
     * Hashes a token for storage. Same token, same hash, so a token sent back by the browser can be looked up.
     *
     * @param token the token to hash
     * @return the token's hash
     */
    String hash(String token);
}
