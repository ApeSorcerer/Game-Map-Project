package com.softwareProject.game_map.service;
import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.model.Team;
import com.softwareProject.game_map.model.Player;
import org.springframework.stereotype.Service;

@Service
public class TeamService {

     // Check if team exists, creates team and adds it to room map
    public Team createTeam(Room room, String name){
        long teamId = room.getTeams().size() +1;
        if (room.getTeams().containsKey(teamId)){
            throw new IllegalArgumentException("This team exists already.");
        }
        Team team = new Team(teamId, name);
        room.getTeams().put(teamId,team);
        return team;
    }
    // A player is accessed through room and assigned Team ID
    public void assignPlayer(Room room, long playerId, long teamId){
        Player player = room.getPlayer(playerId);
        if (player == null){
            throw new IllegalArgumentException("Player not found.");
        }
        if (!room.getTeams().containsKey(teamId)){
            throw new IllegalArgumentException("Team not found");
        }
        int teamSizeLimit = room.getSettings() == null ? 0 : room.getSettings().getTeamSize();
        long currentSize = room.getPlayers().stream().filter(member -> member.getTeamId() == teamId).count();
        if (player.getTeamId() != teamId && teamSizeLimit > 0 && currentSize >= teamSizeLimit) throw new IllegalStateException("That team is full.");
        player.setTeamId(teamId);
    }
    // Removing player from team
    public void removePlayer(Room room, long playerId){
        Player player = room.getPlayer(playerId);
        if (player == null){
            throw new IllegalArgumentException("Player not found.");
        }
        player.setTeamId(0);
    }
}
