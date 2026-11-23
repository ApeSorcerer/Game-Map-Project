package com.softwareProject.game_map.adapters.http;
// controller is for api requests

import com.softwareProject.game_map.domain.model.HostAccount;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.Room;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.application.RoomManager;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;

@RestController
@CrossOrigin //Trusts react build
@RequestMapping("/rooms")
public class RoomController {
    private final RoomManager roomManager;
    public RoomController(RoomManager roomManager) {
        this.roomManager = roomManager;
    }

    @PostMapping
    public Room createRoom(@CurrentHost(required = false) HostAccount host, @RequestBody CreateRoomRequest request) {
        if (host != null) return roomManager.createRoom(host.getId(), request.name());
        if (request.playerId() == null) return roomManager.createRoom(request.name());
        if (request.playerId() <= 0) throw new IllegalArgumentException("Player ID must be positive.");
        return roomManager.createRoom(new PlayerId(request.playerId()), request.name());
    }

    @GetMapping("/{roomCode}")
    public Room getRoom(@PathVariable String roomCode){
        Room room = roomManager.getRoom(roomCode);
        if (room == null) throw new com.softwareProject.game_map.application.RoomNotFoundException(roomCode);
        return room;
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

    @PutMapping("/{roomCode}/host")
    public Room transferHost(@PathVariable String roomCode, @RequestBody TransferHostRequest request) {
        return roomManager.transferHost(roomCode, new PlayerId(request.senderId()), new PlayerId(request.targetId()));
    }


    @PostMapping("/{roomCode}/leave/{playerId}")
    public void leaveRoom(
            @PathVariable String roomCode,
            @PathVariable long playerId) {

        roomManager.leaveRoom(roomCode, new PlayerId(playerId));
    }
}
