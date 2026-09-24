package com.softwareProject.game_map.service;
// Manager is for room logic

import com.softwareProject.game_map.model.Room;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class RoomManager {
    Map<String, Room> rooms; //key to value pairs, java version of dict. String is room code


    
    Room getRoom(String roomCode){
        return rooms.get(roomCode);
        //TODO missing room protection, this is just prototype so it doesnt matter for now
    }
}
