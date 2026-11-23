package com.softwareProject.game_map.domain.model;

/**
 * Represents a player who participates in the game
 * <p>Stores the player's identity, role and team assignment
 * Team and role changes are restricted to the domain package</p>
 */
public class Player {
    private final PlayerId id;
    private final String name;
    private PlayerRole role;
    private TeamId teamId;

    /**
     * Creates a new palyer with ID and username
     * Initially player does not have a role or team assignment
     * @param id unique player ID
     * @param name player's username
     * @throws IllegalArgumentException if the ID or username is not valid
     */
    public Player(PlayerId id, String name) {
        if (id == null) {
            throw new IllegalArgumentException("Player ID is required");
        }
        if (name == null || name.trim().isBlank() || name.trim().length() > 24){
            throw new IllegalArgumentException("Username must be 1 to 24 characters");
        }
        this.id = id;
        this.name = name;
        this.role = null;
        this.teamId = TeamId.UNASSIGNED;
    }
    private Player(PlayerId id, String name, PlayerRole role, TeamId teamId) {
        if (id == null) {
            throw new IllegalArgumentException("Player ID is required");
        }

        if (name == null || name.isBlank() || name.trim().length() > 24) {
            throw new IllegalArgumentException(
                    "Username must be 1 to 24 characters"
            );
        }

        if (teamId == null) {
            throw new IllegalArgumentException("Team ID is required");
        }

        this.id = id;
        this.name = name.trim();
        this.role = role;
        this.teamId = teamId;
    }

    /**
     * Reconstructs player from previously saved state
     * @param id player's ID
     * @param name player's username
     * @param role player's existing role
     * @param teamId player's team assignment
     * @return reconstructed player
     * @throws IllegalArgumentException if the saved player data is not valid
     */
    public static Player reconstitute(
            PlayerId id,
            String name,
            PlayerRole role,
            TeamId teamId
    ) {
        return new Player(id, name, role, teamId);
    }

    // -------- Getters --------
    public PlayerId getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public PlayerRole getRole() {
        return role;
    }

    public TeamId getTeamId() {
        return teamId;
    }

    /* ----------------- Setters -----------------
     * !! - Package-private
     * Room is in the same package so it can use these mutators
     * Application services and adapters cannot call them directly.
     */

    /**
     * Changes player's team assignment
     * @param teamId the new team ID
     * @throws IllegalArgumentException if team ID is null
     */
    void assignToTeam(TeamId teamId) {
        if (teamId == null) {
            throw new IllegalArgumentException("Team ID is required");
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
