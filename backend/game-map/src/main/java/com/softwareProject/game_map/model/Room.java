package com.softwareProject.game_map.model;
import java.util.ArrayList;
public class Room {
    GameSettings settings;
    ArrayList<Player> players;
    private Player host;
    String roomCode;

    public Room(Player host, String roomCode){
        players = new ArrayList<>();
        this.host = host;
        this.roomCode = roomCode;
        players.add(host);

    }

    public void applySettings(GameSettings settings){
        this.settings = settings;
    }
    public GameSettings getSettings(){
        return settings;
    }
    public void addPlayer(Player player){
        players.add(player);
    }
    public String getRoomCode(){
        return roomCode;
    }
    public Player getHost(){
        return host;
    }
    public ArrayList<Player> getPlayers(){
        return players;
    }
    public Player getPlayer(long id){
        for (Player player : players) {
            if (player.getId() == id) {
                return player;
            }
        }
        return null;
    }


}
