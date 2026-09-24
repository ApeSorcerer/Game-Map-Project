package com.softwareProject.game_map.service;
// Manager is for room logic

import com.softwareProject.game_map.model.Player;
import com.softwareProject.game_map.model.Room;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class RoomManager {
    Map<String, Room> rooms; //key to value pairs, java version of dict. String is room code

    public RoomManager() {
        rooms = new HashMap<>();
    }
    public Room createRoom(){
        String thisCode = generateRoomCode();
        Player host = new Player(123456, "Host Guy");
        Room thisRoom = new Room(host, thisCode);
        rooms.put(thisCode, thisRoom);
        return thisRoom;
    }

    public Room getRoom(String roomCode){
        return rooms.get(roomCode);
        //TODO invalid code error protection, this is just prototype so it doesnt matter for now
    }

    private String generateRoomCode(){
        //TODO Actual implementation
        return "ABC123";
    }

}
