package com.softwareProject.vantage.application;


public class TooManyLoginAttemptsException extends RuntimeException {
    public TooManyLoginAttemptsException() {
        super("Too many attempts. Wait a few minutes and try again.");
    }
}
