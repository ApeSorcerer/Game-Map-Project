package com.softwareProject.game_map.domain.model;

public class Player {
    private final long id;
    private final String name;
    private PlayerRole role;
    private long teamId;


    public Player(long id, String name) {
        if (name == null || name.trim().isBlank() || name.trim().length() > 24){
            throw new IllegalArgumentException("Username must be 1 to 24 characters");
        }
        this.id = id;
        this.name = name;
        this.role = null;
        this.teamId = 0;
    }
    private Player(long id, String name, PlayerRole role, long teamId) {
        if (id <= 0) {
            throw new IllegalArgumentException("Player ID must be positive");
        }

        if (name == null || name.isBlank() || name.trim().length() > 24) {
            throw new IllegalArgumentException(
                    "Username must be 1 to 24 characters"
            );
        }

        if (teamId < 0) {
            throw new IllegalArgumentException("Team ID cannot be negative");
        }

        this.id = id;
        this.name = name.trim();
        this.role = role;
        this.teamId = teamId;
    }
    public static Player reconstitute(
            long id,
            String name,
            PlayerRole role,
            long teamId
    ) {
        return new Player(id, name, role, teamId);
    }

    // -------- Getters --------
    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public PlayerRole getRole() {
        return role;
    }

    public long getTeamId() {
        return teamId;
    }

    /* ----------------- Setters -----------------
     * !! - Package-private
     * Room is in the same package so it can use these mutators
     * Application services and adapters cannot call them directly.
     */

    void assignToTeam(long teamId) {
        if (teamId < 0) {
            throw new IllegalArgumentException("Team ID cannot be negative");
        }

        this.teamId = teamId;
    }

    void changeRole(PlayerRole role) {
        if (role == null) {
            throw new IllegalArgumentException("Player role is required");
        }

        this.role = role;
    }

}
