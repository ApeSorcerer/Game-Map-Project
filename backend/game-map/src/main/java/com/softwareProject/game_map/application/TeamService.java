package com.softwareProject.game_map.application;
import com.softwareProject.game_map.domain.model.Team;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.model.TeamId;
import org.springframework.stereotype.Service;

/**
 * Application service provides team management operations
 * <p>Delegates team creation, assignment and removal requests to RoomManager, where the rooms domain rules are enforced</p>
 */
@Service
public class TeamService {
    private final RoomManager roomManager;

    /**
     * Creates the team service
     * @param roomManager the service managing room operations
     */
    public TeamService(RoomManager roomManager) { this.roomManager = roomManager; }

    /**
     * Creates a team within the specified room
     * @param roomCode room identifier
     * @param playerId requesting player
     * @param name team name
     * @return created team
     */
    public Team createTeam(String roomCode, PlayerId playerId, String name){
        return roomManager.createTeam(roomCode, playerId, name);
    }
    /**
     * Assigns a player to existing team
     * @param roomCode room identifer
     * @param senderId requesting player
     * @param playerId player being assigned
     * @param teamId destination team
     */
    public void assignPlayer(String roomCode, PlayerId senderId, PlayerId playerId, TeamId teamId){
        roomManager.assignPlayerToTeam(roomCode, senderId, playerId, teamId);
    }
    public void removePlayer(String roomCode, PlayerId playerId) {
        roomManager.removePlayerFromTeam(roomCode, playerId);
    }
}
