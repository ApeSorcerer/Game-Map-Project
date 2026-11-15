package com.softwareProject.game_map.application;

/** Thrown when a request needs a signed-in host and has no valid sign-in, or the password is wrong. */
public class HostAuthenticationException extends RuntimeException {
    public HostAuthenticationException(String message) {
        super(message);
    }
}
