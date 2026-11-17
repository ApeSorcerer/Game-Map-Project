package com.softwareProject.game_map.adapters.http;

import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.softwareProject.game_map.application.HostAuthenticationException;
import com.softwareProject.game_map.application.TooManyLoginAttemptsException;
import com.softwareProject.game_map.application.UsernameTakenException;

// Host sign-in errors, as JSON like ApiExceptionHandler's. These exceptions aren't subclasses of the ones
// ApiExceptionHandler handles, so the two never compete for the same exception.
@RestControllerAdvice
public class HostAuthExceptionHandler {

    @ExceptionHandler(HostAuthenticationException.class)
    public ResponseEntity<Map<String, String>> unauthorized(HostAuthenticationException exception) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(UsernameTakenException.class)
    public ResponseEntity<Map<String, String>> usernameTaken(UsernameTakenException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(TooManyLoginAttemptsException.class)
    public ResponseEntity<Map<String, String>> tooManyAttempts(TooManyLoginAttemptsException exception) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("message", exception.getMessage()));
    }
}
