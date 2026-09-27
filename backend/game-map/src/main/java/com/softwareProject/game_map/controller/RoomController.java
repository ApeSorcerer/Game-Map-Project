package com.softwareProject.game_map.controller;
// controller is for api requests

import com.softwareProject.game_map.model.GameSettings;
import com.softwareProject.game_map.model.Player;
import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.model.UpdateSettingsRequest;
import com.softwareProject.game_map.service.RoomManager;
import org.springframework.web.bind.annotation.*;

@RestController
@CrossOrigin(origins = "http://localhost:5173") //Trusts react build
@RequestMapping("/rooms")
public class RoomController {
    private final RoomManager roomManager;
    public RoomController(RoomManager roomManager) {
        this.roomManager = roomManager;
    }

    //recieves create request:
    @PostMapping
    public Room createRoom(@RequestBody Player player) {
        return roomManager.createRoom(player);
    }

    @GetMapping("/{roomCode}")
    public Room getRoom(@PathVariable String roomCode){
        return roomManager.getRoom(roomCode);
    }

    //TODO Now we actually need react to talk to spring, so that react can send player data like name
    @PostMapping("/{roomCode}/join")
    public Room joinRoom(@PathVariable String roomCode, @RequestBody Player player){
        return roomManager.joinRoom(roomCode, player);
    }
    @PutMapping("/{roomCode}/settings")
    public Room updateSettings(@PathVariable String roomCode, @RequestBody UpdateSettingsRequest request) {

        return roomManager.updateSettings(roomCode, request.getPlayerId(), request.getSettings());
    }
}
