package com.softwareProject.game_map.adapters.http;
// controller is for api requests

import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.Room;
import com.softwareProject.game_map.application.RoomManager;
import com.softwareProject.game_map.adapters.websocket.WebSocketMessageService;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;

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
    public Room createRoom(@RequestBody PlayerRequest request) {
        Player player = new Player(request.id(), request.name());
        return roomManager.createRoom(player);
    }

    @GetMapping("/{roomCode}")
    public Room getRoom(@PathVariable String roomCode){
        return roomManager.getRoom(roomCode);
    }

    @PostMapping("/{roomCode}/join")
    public Room joinRoom(
            @PathVariable String roomCode,
            @RequestBody PlayerRequest request
    ) throws Exception {
        Player player = new Player(request.id(), request.name());

        Room room = roomManager.joinRoom(roomCode, player);
        webSocketMessageService.broadcastLobbyUpdate(roomCode, room);
        return room;
    }


    // ResponseEntity is a complete HTTP response (status code + body) instead of just room.
    @PutMapping("/{roomCode}/settings")
    public ResponseEntity<?> updateSettings(@PathVariable String roomCode, @RequestBody UpdateSettingsRequest request) throws Exception{

        if (request.getSettings() == null) {
            return ResponseEntity.badRequest().body("No settings were sent");
        }
        Room updatedRoom = roomManager.updateSettings(roomCode, request.getPlayerId(), request.getSettings());
        webSocketMessageService.broadcastLobbyUpdate(roomCode, updatedRoom);
        return ResponseEntity.ok(updatedRoom);
    }

    @PostMapping("/{roomCode}/leave/{playerId}")
    public void leaveRoom(@PathVariable String roomCode, @PathVariable long playerId) throws Exception {
        roomManager.leaveRoom(roomCode, playerId);
        webSocketMessageService.broadcastLobbyUpdate(roomCode, roomManager.getRoom(roomCode));
    }
}
