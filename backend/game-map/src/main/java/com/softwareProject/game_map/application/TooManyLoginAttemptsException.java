package com.softwareProject.game_map.application;


public class TooManyLoginAttemptsException extends RuntimeException {
    public TooManyLoginAttemptsException() {
        super("Too many attempts. Wait a few minutes and try again.");
    }
}
