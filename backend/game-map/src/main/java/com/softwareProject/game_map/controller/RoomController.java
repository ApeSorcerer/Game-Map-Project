package com.softwareProject.game_map.controller;
// controller is for api requests

import com.softwareProject.game_map.model.GameSettings;
import com.softwareProject.game_map.model.Player;
import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.model.UpdateSettingsRequest;
import com.softwareProject.game_map.service.RoomManager;
import com.softwareProject.game_map.service.WebSocketMessageService;
import org.springframework.web.bind.annotation.*;

@RestController
@CrossOrigin //Trusts react build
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
    public Room createRoom(@RequestBody Player player) {
        return roomManager.createRoom(player);
    }

    @GetMapping("/{roomCode}")
    public Room getRoom(@PathVariable String roomCode){
        return roomManager.getRoom(roomCode);
    }

    @PostMapping("/{roomCode}/join")
    public Room joinRoom(@PathVariable String roomCode, @RequestBody Player player) throws Exception{
        Room room = roomManager.joinRoom(roomCode,player);
        webSocketMessageService.broadcastLobbyUpdate(roomCode, room);
        return room;
    }
    @PutMapping("/{roomCode}/settings")
    public Room updateSettings(@PathVariable String roomCode, @RequestBody UpdateSettingsRequest request) throws Exception {
        webSocketMessageService.broadcastLobbyUpdate(roomCode, roomManager.getRoom(roomCode));
        return roomManager.updateSettings(roomCode, request.getPlayerId(), request.getSettings());
    }
}
