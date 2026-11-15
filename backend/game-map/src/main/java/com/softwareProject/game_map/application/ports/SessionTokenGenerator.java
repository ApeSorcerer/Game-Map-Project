package com.softwareProject.game_map.application.ports;

/** Makes the unguessable tokens hosts sign in with, and the hashes they are stored under. */
public interface SessionTokenGenerator {

    String newToken();

    /** Same token, same hash, so a token sent back by the browser can be looked up. */
    String hash(String token);
}
