package com.softwareProject.game_map.service;
import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.model.Team;
import com.softwareProject.game_map.model.Player;
import org.springframework.stereotype.Service;

@Service
public class TeamService {

    public Team createTeam(Room room, long playerId, String name){
        return room.createTeam(playerId,name);
    }
    public void assignPlayer(Room room, long senderId, long playerId, long teamId){
        room.assignPlayerToTeam(senderId,playerId,teamId);
    }
    public void removePlayer(Room room, long playerId) {
        room.removePlayerFromTeam(playerId);
    }
}
