package com.softwareProject.game_map.service;
// Manager is for room logic

import com.softwareProject.game_map.model.GameSettings;
import com.softwareProject.game_map.model.Player;
import com.softwareProject.game_map.model.Room;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;


@Service
public class RoomManager {
    private static final SecureRandom secureRandom = new SecureRandom();

    Map<String, Room> rooms; //key to value pairs, java version of dict. String is room code

    public RoomManager() {
        rooms = new HashMap<>();
    }
    public Room createRoom(){
        String thisCode = generateRoomCode();
        Player host = new Player(123456, "Host Guy"); //TODO change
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
        room.addPlayer(player);
        return room;
    }
    public Room updateSettings(String roomCode, GameSettings settings){
        Room room = rooms.get(roomCode);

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
