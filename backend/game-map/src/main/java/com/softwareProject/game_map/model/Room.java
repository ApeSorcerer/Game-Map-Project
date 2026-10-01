package com.softwareProject.game_map.model;
import java.util.ArrayList;
public class Room {
    GameSettings settings;
    ArrayList<Player> players;
    Player Host;
    String roomCode;

    public Room(Player Host, String roomCode){
        players = new ArrayList<>();
        this.Host = Host;
        this.roomCode = roomCode;
        players.add(Host);

    }

    public void applySettings(GameSettings settings){
        this.settings = settings;
    }
    public void addPlayer(Player player){
        players.add(player);
    }

    public String getRoomCode(){
        return roomCode;
    }
    public Player getHost(){
        return Host;
    }
    public ArrayList<Player> getPlayers(){
        return players;
    }
    public GameSettings getSettings(){
        return settings;
    }
    public Player getPlayer(long playerId){
        for (Player player: players){
            if (player.getId() == playerId){
                return  player;
            }
        }
        return null;
    }

}
