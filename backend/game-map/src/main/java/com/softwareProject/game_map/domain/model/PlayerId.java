package com.softwareProject.game_map.domain.model;

public record PlayerId(long value) {
    public PlayerId {
        if (value <= 0) {
            throw new IllegalArgumentException("Player ID must be positive");
        }
    }
}
