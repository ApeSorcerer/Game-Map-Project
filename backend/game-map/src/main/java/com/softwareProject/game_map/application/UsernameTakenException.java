package com.softwareProject.game_map.application;

/** Thrown when someone tries to register a username another host already owns. */
public class UsernameTakenException extends RuntimeException {
    public UsernameTakenException() {
        super("That username is taken. Sign in instead, or pick another.");
    }
}
