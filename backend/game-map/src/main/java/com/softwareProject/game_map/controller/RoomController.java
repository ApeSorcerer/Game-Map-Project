package com.softwareProject.game_map.controller;
// controller is for api requests

import com.softwareProject.game_map.model.GameSettings;
import com.softwareProject.game_map.model.Player;
import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.model.UpdateSettingsRequest;
import com.softwareProject.game_map.service.RoomManager;
import com.softwareProject.game_map.service.StormService;
import com.softwareProject.game_map.service.WebSocketMessageService;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;

import com.softwareProject.game_map.model.BoundaryValidator;
import org.springframework.http.ResponseEntity;

@RestController
@CrossOrigin //Trusts react build
@RequestMapping("/rooms")
public class RoomController {
    private final RoomManager roomManager;
    private final WebSocketMessageService webSocketMessageService;
    private final StormService stormService;
    public RoomController(RoomManager roomManager,  WebSocketMessageService webSocketMessageService, StormService stormService) {
        this.roomManager = roomManager;
        this.webSocketMessageService = webSocketMessageService;
        this.stormService = stormService;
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


    // ResponseEntity is a complete HTTP response (status code + body) instead of just room.
    @PutMapping("/{roomCode}/settings")
    public ResponseEntity<?> updateSettings(@PathVariable String roomCode, @RequestBody UpdateSettingsRequest request) throws Exception{

        // stops nullPointException on .getBoundary() below
        if (request.getSettings() == null) {
            return ResponseEntity.badRequest().body("No settings were sent");
        }

        Room room = roomManager.getRoom(roomCode);
        // Checks if room exists
        if (room == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND) // 404
                    .body("That room does not exist.");
        }
        // Checks if game has started, cant edit settings during game.
        if (room.isStarted()) {
            return ResponseEntity.status(HttpStatus.CONFLICT) // 409 
                    .body("The game has already started, settings can't be changed");
        }

        // Checks boundary validator
        String error = BoundaryValidator.validate(request.getSettings().getBoundary());
        // If an error response from validator was sent, something went wrong in validator.
        if (error != null) {
            return ResponseEntity.badRequest().body(error);
        }
        
        Room updatedRoom = roomManager.updateSettings(roomCode, request.getPlayerId(), request.getSettings());
        webSocketMessageService.broadcastLobbyUpdate(roomCode, updatedRoom);
        return ResponseEntity.ok(updatedRoom);
    }

    @PostMapping("/{roomCode}/leave/{playerId}")
    public void leaveRoom(@PathVariable String roomCode, @PathVariable long playerId) throws Exception {
        roomManager.leaveRoom(roomCode, playerId);
        Room remaining = roomManager.getRoom(roomCode);
        if (remaining == null) stormService.stop(roomCode);
        webSocketMessageService.broadcastLobbyUpdate(roomCode, remaining);
    }
}
