package com.softwareProject.game_map.service;

import com.softwareProject.game_map.model.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;
import java.security.SecureRandom;
import java.time.Clock;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;


@Service
@Transactional
public class RoomManager {
    private static final SecureRandom secureRandom = new SecureRandom();

    private final GameSessionRepository roomRepository;
    private final RoomConnectionRegistry connections;
    private final UavStateRegistry uavStates;
    private final Clock clock;

    public RoomManager(GameSessionRepository roomRepository, RoomConnectionRegistry connections, UavStateRegistry uavStates,
                       Clock clock) {
        this.roomRepository = roomRepository;
        this.connections = connections;
        this.uavStates = uavStates;
        this.clock = clock;
    }
    public Room createRoom(Player host){
        RoomCode thisCode = generateRoomCode();
        Room thisRoom = new Room(host, thisCode);

        roomRepository.save(thisRoom);
        return thisRoom;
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
        return room;
    }
    public Room updateSettings(String roomCode, long playerId, GameSettings settings){

        Room room = getRoomOrThrow(roomCode);
        room.updateSettings(playerId,settings);
        roomRepository.save(room);
        return room;
    }
    public Team createTeam(String roomCode, long playerId, String name) {
        Room room = getRoomOrThrow(roomCode);
        if (room.getHost().getId() != playerId) throw new IllegalArgumentException("Host can only create teams.");
        Team team = room.createTeam(name);
        roomRepository.save(room);
        return team;
    }
    public Room assignPlayerToTeam(String roomCode, long playerId, long teamId) {
        Room room = getRoomOrThrow(roomCode);
        room.assignPlayerToTeam(playerId, teamId);
        roomRepository.save(room);
        return room;
    }
    public Room removePlayerFromTeam(String roomCode, long playerId) {
        Room room = getRoomOrThrow(roomCode);
        room.removePlayerFromTeam(playerId);
        roomRepository.save(room);
        return room;
    }
    private Room getRoomOrThrow(String roomCode) {
        Room room = getRoom(roomCode);
        if (room == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found.");
        }
        return room;
    }
    public void startGame(String roomCode, long playerId) {
        Room room = getRoomOrThrow(roomCode);

        room.startGame(playerId, clock.millis(), secureRandom.nextLong());

        roomRepository.save(room);
    }
    public void leaveRoom(String roomCode, long playerId) {
        Room room = getRoom(roomCode);
        if (room == null) {
            return;
        }
        if (room.getHost().getId() == playerId) {
            roomRepository.deleteByRoomCode(new RoomCode(roomCode));
            connections.removeRoom(roomCode);
            uavStates.removeRoom(roomCode);
        } else {
            room.removePlayer(playerId);
            roomRepository.save(room);
            connections.removePlayer(roomCode, playerId);
            uavStates.removePlayer(roomCode, playerId);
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
