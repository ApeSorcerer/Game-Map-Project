package com.softwareProject.game_map.adapters.http;
// controller is for api requests

import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.Room;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.application.RoomManager;
import com.softwareProject.game_map.application.StormService;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;

@RestController
@CrossOrigin //Trusts react build
@RequestMapping("/rooms")
public class RoomController {
    private final RoomManager roomManager;
    private final StormService stormService;
    public RoomController(RoomManager roomManager, StormService stormService) {
        this.roomManager = roomManager;
        this.stormService = stormService;
    }

    //recieves create request:
    @PostMapping
    public Room createRoom(@RequestBody PlayerRequest request) {
        Player player = new Player(new PlayerId(request.id()), request.name());
        return roomManager.createRoom(player);
    }

    @GetMapping("/{roomCode}")
    public Room getRoom(@PathVariable String roomCode){
        return roomManager.getRoom(roomCode);
    }

    @PostMapping("/{roomCode}/join")
    public Room joinRoom(
            @PathVariable String roomCode,
            @RequestBody PlayerRequest request) {

        Player player = new Player(new PlayerId(request.id()), request.name());
        return roomManager.joinRoom(roomCode, player);
    }


    // ResponseEntity is a complete HTTP response (status code + body) instead of just room.
    @PutMapping("/{roomCode}/settings")
    public ResponseEntity<?> updateSettings(
            @PathVariable String roomCode,
            @RequestBody UpdateSettingsRequest request) {

        if (request.getSettings() == null) {
            return ResponseEntity.badRequest().body("No settings were sent");
        }
        Room updatedRoom = roomManager.updateSettings(
                roomCode,
                new PlayerId(request.getPlayerId()),
                request.getSettings()
        );
        return ResponseEntity.ok(updatedRoom);
    }


    @PostMapping("/{roomCode}/leave/{playerId}")
    public void leaveRoom(
            @PathVariable String roomCode,
            @PathVariable long playerId) {

        roomManager.leaveRoom(roomCode, new PlayerId(playerId));
        stormService.onPlayerLeft(roomCode);
    }
}
