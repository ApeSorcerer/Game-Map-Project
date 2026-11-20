package com.softwareProject.game_map.adapters.http;
// controller is for api requests

import com.softwareProject.game_map.application.PlayerSessionTokenService;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.Room;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.application.RoomManager;
import com.softwareProject.game_map.application.PlayerSessionTokenService.PlayerIdentity;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import java.util.concurrent.atomic.AtomicLong;

import java.util.Map;

@RestController
@CrossOrigin //Trusts react build
@RequestMapping("/rooms")
public class RoomController {
    private final RoomManager roomManager;
    private final PlayerSessionTokenService tokenService;
    private final AtomicLong nextPlayerId = new AtomicLong(1);
    public RoomController(RoomManager roomManager, PlayerSessionTokenService tokenService) {
        this.roomManager = roomManager;
        this.tokenService = tokenService;
    }

    //recieves create request:
    @PostMapping
    public Map<String,Object> createRoom(@RequestBody PlayerRequest request) {
        Player player = new Player(new PlayerId(nextPlayerId.getAndIncrement()),request.name());
        Room room = roomManager.createRoom(player);
        String token = tokenService.createToken(room.getRoomCode(),player.getId().value()
        );
        return Map.of("room",room,"playerId",player.getId().value(),"token",token);
    }

    @GetMapping("/{roomCode}")
    public Room getRoom(@PathVariable String roomCode){
        return roomManager.getRoom(roomCode);
    }

    @PostMapping("/{roomCode}/join")
    public Map<String, Object> joinRoom(
            @PathVariable String roomCode,
            @RequestBody PlayerRequest request) {

        Player player = new Player(new PlayerId(nextPlayerId.getAndIncrement()),request.name());
        Room room = roomManager.joinRoom(roomCode,player);
        String token = tokenService.createToken(roomCode,player.getId().value());
        return Map.of("room",room,"playerId",player.getId().value(),"token",token);
    }


    // ResponseEntity is a complete HTTP response (status code + body) instead of just room.
    @PutMapping("/{roomCode}/settings")
    public ResponseEntity<?> updateSettings(
            @PathVariable String roomCode,
            @AuthenticationPrincipal PlayerIdentity identity,
            @RequestBody UpdateSettingsRequest request) {

        if (!identity.roomCode().equals(roomCode)) {
            return ResponseEntity.status(403).body("Token does not belong to this room");
        }
        if (request.getSettings() == null) {
            return ResponseEntity.badRequest().body("No settings were sent");
        }
        if (request.getSettings() == null){
            return ResponseEntity.badRequest().body("No settings sent");
        }
        Room room = roomManager.getRoom(roomCode);
        if (room == null) {
            return ResponseEntity.notFound().build();
        }

        if (!room.getHost().getId().equals(new PlayerId(identity.playerId()))) {
            return ResponseEntity.status(403)
                    .body("Only host can change settings");
        }

        Room updatedRoom = roomManager.updateSettings(
                roomCode,
                new PlayerId(identity.playerId()),
                request.getSettings()
        );

        return ResponseEntity.ok(updatedRoom);
    }
}
