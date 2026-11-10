package com.softwareProject.game_map.application;
import com.softwareProject.game_map.domain.model.Team;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.model.TeamId;
import org.springframework.stereotype.Service;

@Service
public class TeamService {
    private final RoomManager roomManager;

    public TeamService(RoomManager roomManager) { this.roomManager = roomManager; }
    public Team createTeam(String roomCode, PlayerId playerId, String name){
        return roomManager.createTeam(roomCode, playerId, name);
    }
    public void assignPlayer(String roomCode, PlayerId senderId, PlayerId playerId, TeamId teamId){
        roomManager.assignPlayerToTeam(roomCode, senderId, playerId, teamId);
    }
    public void removePlayer(String roomCode, PlayerId playerId) {
        roomManager.removePlayerFromTeam(roomCode, playerId);
    }
}
