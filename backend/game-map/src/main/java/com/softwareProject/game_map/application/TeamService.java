package com.softwareProject.game_map.application;
import com.softwareProject.game_map.domain.model.Team;
import org.springframework.stereotype.Service;

@Service
public class TeamService {
    private final RoomManager roomManager;

    public TeamService(RoomManager roomManager) { this.roomManager = roomManager; }
    public Team createTeam(String roomCode, long playerId, String name){
        return roomManager.createTeam(roomCode, playerId, name);
    }
    public void assignPlayer(String roomCode, long senderId, long playerId, long teamId){
        roomManager.assignPlayerToTeam(roomCode, senderId, playerId, teamId);
    }
    public void removePlayer(String roomCode, long playerId) {
        roomManager.removePlayerFromTeam(roomCode, playerId);
    }
}
