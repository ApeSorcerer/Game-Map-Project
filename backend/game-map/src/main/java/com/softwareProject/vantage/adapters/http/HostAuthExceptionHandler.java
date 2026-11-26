package com.softwareProject.vantage.adapters.http;

import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.softwareProject.vantage.application.exceptions.HostAuthenticationException;
import com.softwareProject.vantage.application.exceptions.TooManyLoginAttemptsException;
import com.softwareProject.vantage.application.exceptions.UsernameTakenException;

/**
 * Turns host sign-in errors into JSON responses with a {@code message} field, like {@link ApiExceptionHandler}.
 * These exceptions aren't subclasses of the ones ApiExceptionHandler handles, so the two never compete for the
 * same exception.
 */
@RestControllerAdvice
public class HostAuthExceptionHandler {

    /**
     * Responds 401 Unauthorized, with a {@code WWW-Authenticate: Bearer} header, when a request needs a signed-in
     * host or a sign-in fails.
     *
     * @param exception the authentication failure
     * @return the 401 response
     */
    @ExceptionHandler(HostAuthenticationException.class)
    public ResponseEntity<Map<String, String>> unauthorized(HostAuthenticationException exception) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(Map.of("message", exception.getMessage()));
    }

    /**
     * Responds 409 Conflict when someone registers a username that is already taken.
     *
     * @param exception the conflict
     * @return the 409 response
     */
    @ExceptionHandler(UsernameTakenException.class)
    public ResponseEntity<Map<String, String>> usernameTaken(UsernameTakenException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", exception.getMessage()));
    }

    /**
     * Responds 429 Too Many Requests when a caller has failed to sign in or register too many times recently.
     *
     * @param exception the lockout
     * @return the 429 response
     */
    @ExceptionHandler(TooManyLoginAttemptsException.class)
    public ResponseEntity<Map<String, String>> tooManyAttempts(TooManyLoginAttemptsException exception) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("message", exception.getMessage()));
    }
}
