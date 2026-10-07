package com.softwareProject.game_map.service;
// Manager is for room logic

import com.softwareProject.game_map.model.GameSettings;
import com.softwareProject.game_map.model.Player;
import com.softwareProject.game_map.model.Room;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;


@Service
public class RoomManager {
    private static final SecureRandom secureRandom = new SecureRandom();

    Map<String, Room> rooms; //key to value pairs, java version of dict. String is room code

    public RoomManager() {
        rooms = new ConcurrentHashMap<>();;
    }
    public Room createRoom(Player host){
        String thisCode = generateRoomCode();
        Room thisRoom = new Room(host, thisCode);

        rooms.put(thisCode, thisRoom);
        return thisRoom;
    }

    public Room getRoom(String roomCode){
        return rooms.get(roomCode);
        //TODO invalid code error protection, this is just prototype so it doesnt matter for now
    }

    public Room joinRoom(String roomCode, Player player){
        Room room = getRoom(roomCode);
        if (room == null) {
            throw new RuntimeException("404 Room Not Found");
        }
        room.addPlayer(player);
        return room;
    }
    public Room updateSettings(String roomCode, long playerId, GameSettings settings){
        Room room = rooms.get(roomCode);
        if (room == null) {
            throw new RuntimeException("404 Room Not Found");
        }
        if (room.getHost().getId() != playerId){
            System.out.println("Attempted id: "+ playerId + "   Host ID: " + room.getHost().getId());
            throw new RuntimeException("Only the host has permission to change settings");
        }
        room.applySettings(settings);

        return room;
    }
    //will generate a random 6 digit code, cryptographically secure, and will regenerate if code is already used
    private String generateRoomCode(){

        String stringified;
        do{
            int number = secureRandom.nextInt(900000) + 100000;
            stringified = String.valueOf(number);
        } while(rooms.containsKey(stringified));

        return stringified;
    }

}
