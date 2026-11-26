package com.softwareProject.vantage.application.exceptions;

/** Thrown when a request needs a signed-in host and has no valid sign-in, or the password is wrong. */
public class HostAuthenticationException extends RuntimeException {
    /**
     * Creates the exception.
     *
     * @param message why the request was rejected; it is sent back to the browser
     */
    public HostAuthenticationException(String message) {
        super(message);
    }
}
