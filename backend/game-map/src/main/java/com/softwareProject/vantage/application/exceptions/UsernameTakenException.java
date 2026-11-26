package com.softwareProject.vantage.application.exceptions;

/** Thrown when someone tries to register a username another host already owns. */
public class UsernameTakenException extends RuntimeException {
    /** Creates the exception with a message suggesting the user signs in or picks another username. */
    public UsernameTakenException() {
        super("That username is taken. Sign in instead, or pick another.");
    }
}
