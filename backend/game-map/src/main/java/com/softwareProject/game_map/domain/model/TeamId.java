package com.softwareProject.game_map.domain.model;

public record TeamId(long value) {
    public static final TeamId UNASSIGNED = new TeamId(0);

    public TeamId {
        if (value < 0) {
            throw new IllegalArgumentException("Team ID cannot be negative");
        }
    }

    public boolean isAssigned() {
        return value > 0;
    }

    @Override
    public String toString() {
        return Long.toString(value);
    }
}
