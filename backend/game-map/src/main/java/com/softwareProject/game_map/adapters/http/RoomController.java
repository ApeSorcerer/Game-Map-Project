package com.softwareProject.game_map.adapters.http;
// controller is for api requests

import com.softwareProject.game_map.domain.model.HostAccount;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.Room;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.application.RoomManager;
import com.softwareProject.game_map.application.PlayerSessionTokenService;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;

@RestController
@CrossOrigin(exposedHeaders = "X-Player-Token") //Trusts the frontend and exposes the player session response header.
@RequestMapping("/rooms")
public class RoomController {
    private final RoomManager roomManager;
    private final PlayerSessionTokenService tokenService;
    public RoomController(RoomManager roomManager, PlayerSessionTokenService tokenService) {
        this.roomManager = roomManager;
        this.tokenService = tokenService;
    }

    @PostMapping
    public ResponseEntity<Room> createRoom(@CurrentHost(required = false) HostAccount host, @RequestBody CreateRoomRequest request) {
        if (host != null) return issueToken(roomManager.createRoom(host.getId(), request.name()));
        if (request.playerId() == null) return issueToken(roomManager.createRoom(request.name()));
        if (request.playerId() <= 0) throw new IllegalArgumentException("Player ID must be positive.");
        return issueToken(roomManager.createRoom(new PlayerId(request.playerId()), request.name()));
    }

    @GetMapping("/{roomCode}")
    public Room getRoom(@PathVariable String roomCode){
        Room room = roomManager.getRoom(roomCode);
        if (room == null) throw new com.softwareProject.game_map.application.RoomNotFoundException(roomCode);
        return room;
    }

    @PostMapping("/{roomCode}/join")
    public synchronized ResponseEntity<Room> joinRoom(
            @PathVariable String roomCode,
            @RequestBody PlayerRequest request,
            @RequestHeader(value = "Authorization", required = false) String authorization) {

        Room room = roomManager.getRoom(roomCode);
        if (room == null) throw new com.softwareProject.game_map.application.RoomNotFoundException(roomCode);
        PlayerId requestedId = new PlayerId(request.id());
        Player existingPlayer = room.getPlayer(requestedId);

        if (existingPlayer != null) {
            String existingToken = validatePlayerToken(authorization, roomCode, requestedId.value());
            return ResponseEntity.ok().header("X-Player-Token", existingToken).body(room);
        }

        if (authorization != null) {
            var identity = validatePresentedToken(authorization);
            if (!identity.roomCode().equals(roomCode) || identity.playerId() != requestedId.value()) {
                throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "Player token does not match this player and room");
            }
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "Player session is no longer a member of this room");
        }

        Player player = new Player(requestedId, request.name());
        Room joinedRoom = roomManager.joinRoom(roomCode, player);
        String token = tokenService.createToken(roomCode, player.getId().value());
        return ResponseEntity.ok().header("X-Player-Token", token).body(joinedRoom);
    }

    private ResponseEntity<Room> issueToken(Room room) {
        return ResponseEntity.ok().header("X-Player-Token", tokenService.createToken(room.getRoomCode(), room.getHost().getId().value())).body(room);
    }


    // ResponseEntity is a complete HTTP response (status code + body) instead of just room.
    @PutMapping("/{roomCode}/settings")
    public ResponseEntity<?> updateSettings(
            @PathVariable String roomCode,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody UpdateSettingsRequest request) {

        validatePlayerToken(authorization, roomCode, request.getPlayerId());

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
    public Room transferHost(@PathVariable String roomCode, @RequestHeader(value = "Authorization", required = false) String authorization, @RequestBody TransferHostRequest request) {
        validatePlayerToken(authorization, roomCode, request.senderId());
        return roomManager.transferHost(roomCode, new PlayerId(request.senderId()), new PlayerId(request.targetId()));
    }


    @PostMapping("/{roomCode}/leave/{playerId}")
    public void leaveRoom(
            @PathVariable String roomCode,
            @PathVariable long playerId,
            @RequestHeader(value = "Authorization", required = false) String authorization) {

        validatePlayerToken(authorization, roomCode, playerId);

        roomManager.leaveRoom(roomCode, new PlayerId(playerId));
    }

    private String validatePlayerToken(String authorization, String roomCode, long playerId) {
        var identity = validatePresentedToken(authorization);
        if (!identity.roomCode().equals(roomCode) || identity.playerId() != playerId)
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "Player token does not match this player and room");
        return authorization.substring(7);
    }

    private PlayerSessionTokenService.PlayerIdentity validatePresentedToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer "))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED, "Player session required");
        try {
            return tokenService.validateToken(authorization.substring(7));
        } catch (IllegalArgumentException invalid) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED, "Invalid player session");
        }
    }
}
