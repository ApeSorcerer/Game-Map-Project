package com.softwareProject.game_map.application;

/** Thrown when a username has had too many wrong passwords recently. */
public class TooManyLoginAttemptsException extends RuntimeException {
    public TooManyLoginAttemptsException() {
        super("Too many wrong passwords. Wait a few minutes and try again.");
    }
}
