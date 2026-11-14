package com.softwareProject.game_map.adapters.http;

import com.softwareProject.game_map.application.PresetAccessDeniedException;
import com.softwareProject.game_map.application.PresetNotFoundException;
import com.softwareProject.game_map.application.RoomNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;

import java.util.Map;

// Handles exceptions for every controller, returns values as JSON.
@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(RoomNotFoundException.class)
    public org.springframework.http.ResponseEntity<Map<String, String>> notFound(RoomNotFoundException exception) {
        return org.springframework.http.ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(PresetNotFoundException.class)
    public org.springframework.http.ResponseEntity<Map<String, String>> presetNotFound(PresetNotFoundException exception) {
        return org.springframework.http.ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(PresetAccessDeniedException.class)
    public org.springframework.http.ResponseEntity<Map<String, String>> forbidden(PresetAccessDeniedException exception) {
        return org.springframework.http.ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public org.springframework.http.ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException exception) {
        return org.springframework.http.ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public org.springframework.http.ResponseEntity<Map<String, String>> conflict(IllegalStateException exception) {
        return org.springframework.http.ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", exception.getMessage()));
    }

    // Covers bad boundary / GeoPoint
    // Catches HttpMessageNotReadableException (spring throws when cant turn JSON into object)
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public org.springframework.http.ResponseEntity<Map<String, String>> unreadable(HttpMessageNotReadableException exception) {
        // Finds innermost exception (IllegalArgumentException), skips spring and Jackson wrappers.
        Throwable cause = exception.getMostSpecificCause();
        String message = "The request body is invalid."; //default
        if (cause instanceof IllegalArgumentException && cause.getMessage() != null) {
            // Builds message
            message = cause.getMessage(); //only IllegalArgumentException
        }
        //Map.of throws null value
        return org.springframework.http.ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
