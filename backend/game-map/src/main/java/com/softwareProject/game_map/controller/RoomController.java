package com.softwareProject.game_map.controller;
// controller is for api requests

import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.service.RoomManager;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/rooms")
public class RoomController {
    private final RoomManager roomManager;
    public RoomController(RoomManager roomManager) {
        this.roomManager = roomManager;
    }

    //recieves create request:
    @PostMapping
    public Room createRoom(){
        return roomManager.createRoom();
    }

    @GetMapping("/{roomCode}")
    public Room getRoom(@PathVariable String roomCode){
        return roomManager.getRoom(roomCode);
    }

}
