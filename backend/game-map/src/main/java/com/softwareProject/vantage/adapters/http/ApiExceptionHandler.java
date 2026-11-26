package com.softwareProject.vantage.adapters.http;

import com.softwareProject.vantage.application.exceptions.PresetAccessDeniedException;
import com.softwareProject.vantage.application.exceptions.PresetNotFoundException;
import com.softwareProject.vantage.application.exceptions.RoomNotFoundException;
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

    /**
     * Handles request bodies that couldn't be turned into objects returning 400 Bad request.
     * <p>
     * An invalid boundary fails inside its constructor while Jackson reads the request,
     * so it arrive here wrapped in this exception.  If the innermost cause is an
     * {@link IllegalArgumentException} from domain validation, its message is returned
     * so the frontend can use it.  otherwise a general message is used.
     * 
     * @param exception the exception Spring threw while reading the request body.
     * @return a 400 response with a {@code message} field.
     */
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
