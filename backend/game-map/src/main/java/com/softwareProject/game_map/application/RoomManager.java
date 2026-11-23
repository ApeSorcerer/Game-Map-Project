package com.softwareProject.game_map.application;


import com.softwareProject.game_map.domain.model.*;
import com.softwareProject.game_map.domain.repository.RoomRepository;
import com.softwareProject.game_map.application.ports.ConnectionRegistry; // now uses interface instead of implementation
import com.softwareProject.game_map.application.ports.PowerupStateRepository;// now uses interface instead of implementation
import com.softwareProject.game_map.application.ports.SeekAndDestroyTargetRepository;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.stereotype.Service;
import java.security.SecureRandom;
import com.softwareProject.game_map.application.ports.RoomUpdateNotifier;


@Service
@Transactional
public class RoomManager {
    private static final SecureRandom secureRandom = new SecureRandom();

    private final RoomRepository roomRepository;
    private final ConnectionRegistry connections;
    private final PowerupStateRepository powerupStates;
    private final SeekAndDestroyTargetRepository seekAndDestroyTargets;
    private final LocationVisibilityService locationVisibilityService;

    private final RoomUpdateNotifier roomUpdateNotifier;

    public RoomManager(RoomRepository roomRepository, ConnectionRegistry connections, PowerupStateRepository powerupStates,
                       SeekAndDestroyTargetRepository seekAndDestroyTargets,
                       RoomUpdateNotifier roomUpdateNotifier, LocationVisibilityService locationVisibilityService) {
        this.roomRepository = roomRepository;
        this.connections = connections;
        this.powerupStates = powerupStates;
        this.seekAndDestroyTargets = seekAndDestroyTargets;
        this.locationVisibilityService = locationVisibilityService;
        this.roomUpdateNotifier = roomUpdateNotifier;
    }

    // The host plays under their signed-in account's id, so the room and their presets share one owner.
    public Room createRoom(PlayerId hostId, String hostName){
        Player host = new Player(hostId, hostName);
        RoomCode thisCode = generateRoomCode();
        Room thisRoom = new Room(host, thisCode);

        roomRepository.save(thisRoom);
        return thisRoom;
    }

    /** Creates an anonymous host identity when the client does not provide one. */
    public Room createRoom(String hostName) {
        // Retry persistence conflicts so a random anonymous ID cannot reuse a host ID
        // already stored by another room. Room saves enforce host ID uniqueness.
        for (int attempt = 0; attempt < 5; attempt++) {
            long playerId = secureRandom.nextLong(1L, 9_007_199_254_740_992L);
            try {
                return createRoom(new PlayerId(playerId), hostName);
            } catch (org.springframework.dao.DataIntegrityViolationException collision) {
                if (attempt == 4) throw collision;
            }
        }
        throw new IllegalStateException("Unable to allocate anonymous host ID.");
    }

    @Transactional(readOnly = true)
    public Room getRoom(String roomCode){
        try {
            return roomRepository.findByRoomCode(new RoomCode(roomCode)).orElse(null);
        } catch (IllegalArgumentException invalidCode) {
            return null;
        }
    }

    public Room joinRoom(String roomCode, Player player){
        Room room = getRoomOrThrow(roomCode);
        room.addPlayer(player);

        roomRepository.save(room);
        roomUpdateNotifier.notifyRoomUpdated(roomCode, room);


        return room;
    }
    public Room updateSettings(String roomCode, PlayerId playerId, GameSettings settings){

        Room room = getRoomOrThrow(roomCode);
        room.updateSettings(playerId,settings);
        roomRepository.save(room);
        roomUpdateNotifier.notifyRoomUpdated(roomCode, room);

        return room;
    }
    public Room transferHost(String roomCode, PlayerId senderId, PlayerId targetId) {
        Room room = getRoomOrThrow(roomCode);
        room.transferHost(senderId, targetId);
        roomRepository.save(room);
        roomUpdateNotifier.notifyRoomUpdated(roomCode, room);
        return room;
    }
    public Team createTeam(String roomCode, PlayerId playerId, String name) {
        Room room = getRoomOrThrow(roomCode);
        Team team = room.createTeam(playerId, name);
        roomRepository.save(room);
        return team;
    }
    public Room assignPlayerToTeam(String roomCode, PlayerId senderId, PlayerId playerId, TeamId teamId) {
        Room room = getRoomOrThrow(roomCode);
        room.assignPlayerToTeam(senderId, playerId, teamId);
        roomRepository.save(room);
        return room;
    }
    public Room removePlayerFromTeam(String roomCode, PlayerId playerId) {
        Room room = getRoomOrThrow(roomCode);
        room.removePlayerFromTeam(playerId);
        roomRepository.save(room);
        return room;
    }
    private Room getRoomOrThrow(String roomCode) {
        Room room = getRoom(roomCode);
        if (room == null) {
            throw new RoomNotFoundException(roomCode);
        }
        return room;
    }
    public void startGame(String roomCode, PlayerId playerId) {
        Room room = getRoomOrThrow(roomCode);

        room.startGame(playerId);

        roomRepository.save(room);
    }
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void endGame(String roomCode, PlayerId playerId) {
        Room room = getRoomOrThrow(roomCode);
        room.endGame(playerId);

        locationVisibilityService.clearApproximationRoom(roomCode);
        roomRepository.save(room);
        
        powerupStates.removeRoom(roomCode);
        seekAndDestroyTargets.removeRoom(roomCode);
        roomUpdateNotifier.notifyGameEnded(roomCode, room);
        connections.removeRoom(roomCode);
        roomRepository.deleteByRoomCode(new RoomCode(roomCode));
    }
    public void leaveRoom(String roomCode, PlayerId playerId) {
        Room room = getRoomOrThrow(roomCode);
        if (room.getPlayer(playerId) == null) throw new IllegalArgumentException("Player not found");
        if (room.getHost().getId().equals(playerId)) {
            locationVisibilityService.clearApproximationRoom(roomCode);
            roomRepository.deleteByRoomCode(new RoomCode(roomCode));
            connections.removeRoom(roomCode);
            powerupStates.removeRoom(roomCode);
            seekAndDestroyTargets.removeRoom(roomCode);
        } else {
            locationVisibilityService.clearApproximation(roomCode, playerId);
            room.removePlayer(playerId);
            roomRepository.save(room);
            connections.removePlayer(roomCode, playerId);
            powerupStates.removePlayer(roomCode, playerId);
            seekAndDestroyTargets.removePlayer(roomCode, playerId);
            roomUpdateNotifier.notifyRoomUpdated(roomCode, room);
        }
    }
    //will generate a random 6 digit code, cryptographically secure, and will regenerate if code is already used
    private RoomCode generateRoomCode(){
        String stringified;
        do{
            int number = secureRandom.nextInt(900000) + 100000;
            stringified = String.valueOf(number);
        } while(roomRepository.existsByRoomCode(new RoomCode(stringified)));

        RoomCode roomCode = new RoomCode(stringified);
        return roomCode;
    }

}
