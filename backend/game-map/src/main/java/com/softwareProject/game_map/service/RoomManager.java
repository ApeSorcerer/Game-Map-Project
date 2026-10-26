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
        if (room.getHost().getId() != playerId) throw new IllegalArgumentException("Only the host can change settings.");
        if (room.isStarted()) throw new IllegalStateException("Settings cannot be changed after the game starts.");
        validateSettings(settings);
        synchronized (room) {
            if (settings.getPlayerLimit() < room.getPlayers().size()) throw new IllegalArgumentException("Player limit cannot be lower than the current player count.");
            room.applySettings(settings);
        }

        return room;
    }
    public void validateSettings(GameSettings settings) {
        if (settings == null) throw new IllegalArgumentException("Settings are required.");
        if (settings.getPlayerLimit() < GameSettings.MIN_PLAYERS || settings.getPlayerLimit() > GameSettings.MAX_PLAYERS){
            throw new IllegalArgumentException("Player limit must be from " + GameSettings.MIN_PLAYERS+ " to " + GameSettings.MAX_PLAYERS);
        }
        if (settings.getLocationVisibility() == null) throw new IllegalArgumentException("Location visibility is required.");
        if (settings.getTeamSize() < 0 || settings.getTeamSize() > GameSettings.MAX_PLAYERS) throw new IllegalArgumentException("Team size must be from 0 to " + GameSettings.MAX_PLAYERS + ".");
        if (settings.getUAV_cooldown_seconds() < 0 || settings.getUAV_duration_seconds() < 1 || settings.getUAV_radius_meters() < 1) throw new IllegalArgumentException("UAV settings must use positive duration and radius, and a non-negative cooldown.");
        if (settings.getLocationVisibility() == LocationVisibility.VICINITY
                && (!Double.isFinite(settings.getLocationAccuracy())
                || settings.getLocationAccuracy() < GameSettings.MIN_LOCATION_ACCURACY
                || settings.getLocationAccuracy() > GameSettings.MAX_LOCATION_ACCURACY)){

            throw new IllegalArgumentException("Vicinity accuracy must be from " + GameSettings.MIN_LOCATION_ACCURACY
                    +" to " + GameSettings.MAX_LOCATION_ACCURACY + "metres.");
        }
    }
    public void startGame(String roomCode, long playerId) {
        Room room = getRoom(roomCode);
        if (room == null) throw new IllegalArgumentException("Room not found.");
        if (room.getHost().getId() != playerId) throw new IllegalArgumentException("Only the host can start the game.");
        if (room.getSettings() == null) throw new IllegalStateException("The host must save settings before starting the game.");
        synchronized (room) { room.setStarted(true); }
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
