package com.softwareProject.game_map.controller;
// controller is for api requests

import com.softwareProject.game_map.model.Player;
import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.service.RoomManager;
import com.softwareProject.game_map.service.WebSocketMessageService;
import org.springframework.web.bind.annotation.*;

@RestController
@CrossOrigin(origins = "http://localhost:5173") //Trusts react build
@RequestMapping("/rooms")
public class RoomController {
    private final RoomManager roomManager;
    private final WebSocketMessageService webSocketMessageService;
    public RoomController(RoomManager roomManager,  WebSocketMessageService webSocketMessageService) {
        this.roomManager = roomManager;
        this.webSocketMessageService = webSocketMessageService;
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

    //TODO Now we actually need react to talk to spring, so that react can send player data like name
    @PostMapping("/{roomCode}/join")
    public Room joinRoom(@PathVariable String roomCode, @RequestBody Player player) throws Exception{
        Room room = roomManager.joinRoom(roomCode,player);
        webSocketMessageService.broadcastLobbyUpdate(roomCode, room);
        webSocketMessageService.broadcastLobbyUpdate(roomCode,room);
        return room;
    }
}
