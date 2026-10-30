package com.softwareProject.game_map.service;
// Manager is for room logic

import com.softwareProject.game_map.model.*;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;


@Service
public class RoomManager {
    private static final SecureRandom secureRandom = new SecureRandom();

    Map<RoomCode, Room> rooms; // RoomCode value to room

    public RoomManager() {
        rooms = new ConcurrentHashMap<>();;
    }
    public Room createRoom(Player host){
        RoomCode thisCode = generateRoomCode();
        Room thisRoom = new Room(host, thisCode);

        rooms.put(thisCode, thisRoom);
        return thisRoom;
    }

    public Room getRoom(String roomCode){
        try {
            return rooms.get(new RoomCode(roomCode));
        } catch (IllegalArgumentException invalidCode) {
            return null;
        }
        //TODO invalid code error protection, this is just prototype so it doesnt matter for now
    }

    public Room joinRoom(String roomCode, Player player){
        Room room = getRoom(roomCode);
        if (room == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found.");
        }
        synchronized (room) { room.addPlayer(player); }
        return room;
    }
    public Room updateSettings(String roomCode, long playerId, GameSettings settings){
        Room room = getRoom(roomCode);
        if (room == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found.");
        }
        room.updateSettings(playerId,settings);
        return room;
    }
    public void startGame(String roomCode, long playerId) {
        Room room = getRoom(roomCode);
        if (room == null){
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found");
        }
        room.startGame(playerId);
    }
    public void leaveRoom(String roomCode, long playerId) {
        Room room = getRoom(roomCode);
        if (room == null) return;
        if (room.getHost().getId() == playerId) rooms.remove(new RoomCode(roomCode), room);
        else synchronized (room) { room.removePlayer(playerId); }
    }
    //will generate a random 6 digit code, cryptographically secure, and will regenerate if code is already used
    private RoomCode generateRoomCode(){

        String stringified;
        do{
            int number = secureRandom.nextInt(900000) + 100000;
            stringified = String.valueOf(number);
        } while(rooms.containsKey(new RoomCode(stringified)));

        RoomCode roomCode = new RoomCode(stringified);
        return roomCode;
    }

}
