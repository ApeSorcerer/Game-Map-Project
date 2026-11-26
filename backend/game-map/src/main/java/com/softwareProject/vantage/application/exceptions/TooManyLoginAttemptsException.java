package com.softwareProject.vantage.application.exceptions;


/**
 * Thrown when a sign-in or registration is refused because the caller has failed too many times recently.
 */
public class TooManyLoginAttemptsException extends RuntimeException {
    /** Creates the exception with a message asking the user to wait before trying again. */
    public TooManyLoginAttemptsException() {
        super("Too many attempts. Wait a few minutes and try again.");
    }
}
