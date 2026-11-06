package com.softwareProject.game_map.domain.model;

public record LocationAccuracy(double meters) {
    public LocationAccuracy {
        if (!Double.isFinite(meters) || meters < 0) {
            throw new IllegalArgumentException("Location accuracy must be finite and non-negative");
        }
    }
}
