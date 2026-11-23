package com.softwareProject.game_map.application;


import com.softwareProject.game_map.domain.model.*;
import com.softwareProject.game_map.domain.repository.RoomRepository;
import com.softwareProject.game_map.application.ports.ConnectionRegistry; // now uses interface instead of implementation
import com.softwareProject.game_map.application.ports.PowerupStateRepository;// now uses interface instead of implementation
import com.softwareProject.game_map.application.ports.SeekAndDestroyTargetRepository;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;
import java.security.SecureRandom;
import com.softwareProject.game_map.application.ports.RoomUpdateNotifier;


@Service
@Transactional
/**
 * Application service responsible for managing the game rooms
 * <p> Coordinates room creation, player membership, team operations and the game lifecycle through the domain model and repository
 * Also mananges connection cleanup, token revocation and room updates.</p>
 */
public class RoomManager {
    private static final SecureRandom secureRandom = new SecureRandom();

    private final RoomRepository roomRepository;
    private final ConnectionRegistry connections;
    private final PowerupStateRepository powerupStates;
    private final SeekAndDestroyTargetRepository seekAndDestroyTargets;
    private final PlayerSessionTokenService tokenService;
    private final RoomUpdateNotifier roomUpdateNotifier;

    public RoomManager(RoomRepository roomRepository, ConnectionRegistry connections, PowerupStateRepository powerupStates,
                       SeekAndDestroyTargetRepository seekAndDestroyTargets,
                       RoomUpdateNotifier roomUpdateNotifier,PlayerSessionTokenService tokenService) {
        this.roomRepository = roomRepository;
        this.connections = connections;
        this.powerupStates = powerupStates;
        this.seekAndDestroyTargets = seekAndDestroyTargets;
        this.roomUpdateNotifier = roomUpdateNotifier;
        this.tokenService = tokenService;
    }

    /**
     * Creates and saves new room with unique six-digit code
     * @param host player hosting the room
     * @return newly created room
     */
    public Room createRoom(Player host){
        RoomCode thisCode = generateRoomCode();
        Room thisRoom = new Room(host, thisCode);

        roomRepository.save(thisRoom);
        return thisRoom;
    }

    /**
     * Retrieves room using its room code
     * @param roomCode code identifying the room
     * @return room, or null if it does not exist
     */
    @Transactional(readOnly = true)
    public Room getRoom(String roomCode){
        try {
            return roomRepository.findByRoomCode(new RoomCode(roomCode)).orElse(null);
        } catch (IllegalArgumentException invalidCode) {
            return null;
        }
    }

    /**
     * Adds player to existing room and notifies connected players.
     * @param roomCode room identifier
     * @param player player joining
     * @return updated room
     * @throws RoomNotFoundException if room does not exist
     */
    public Room joinRoom(String roomCode, Player player){
        Room room = getRoomOrThrow(roomCode);
        room.addPlayer(player);

        roomRepository.save(room);
        roomUpdateNotifier.notifyRoomUpdated(roomCode, room);


        return room;
    }

    /**
     * Updates rooms settings and broadcasts the updated state
     * @param roomCode roomCode room identifer
     * @param playerId player requesting the update
     * @param settings new settings
     * @return updated room
     * @throws RoomNotFoundException if room does not exist
     * @throws IllegalArgumentException if update violates room rules
     */
    public Room updateSettings(String roomCode, PlayerId playerId, GameSettings settings){

        Room room = getRoomOrThrow(roomCode);
        room.updateSettings(playerId,settings);
        roomRepository.save(room);
        roomUpdateNotifier.notifyRoomUpdated(roomCode, room);

        return room;
    }

    /**
     * Creates and saves team within an existing room
     * @param roomCode room identifier
     * @param playerId player requesting team creation
     * @param name team name
     * @return newly created team
     * @throws RoomNotFoundException if room does not exist
     */
    public Team createTeam(String roomCode, PlayerId playerId, String name) {
        Room room = getRoomOrThrow(roomCode);
        Team team = room.createTeam(playerId, name);
        roomRepository.save(room);
        return team;
    }

    /**
     * Removes a players team assignment and saves the room
     * @param roomCode room identifer
     * @param senderId player requesting the assignment
     * @param playerId player being assigned
     * @param teamId destination team
     * @return updated room
     */
    public Room assignPlayerToTeam(String roomCode, PlayerId senderId, PlayerId playerId, TeamId teamId) {
        Room room = getRoomOrThrow(roomCode);
        room.assignPlayerToTeam(senderId, playerId, teamId);
        roomRepository.save(room);
        return room;
    }

    /**
     *  Removes players team assignment and saves room
     * @param roomCode room identifer
     * @param playerId player being removed from team
     * @return updated room
     */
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

    /**
     * Starts a rooms game and saves the new state
     * @param roomCode room identifier
     * @param playerId player requesting the start game
     * @throws RoomNotFoundException if room does not exist
     */
    public void startGame(String roomCode, PlayerId playerId) {
        Room room = getRoomOrThrow(roomCode);

        room.startGame(playerId);

        roomRepository.save(room);
    }

    /**
     * Handles a player leaving room
     * <p>
     *     If host leaves, room is deleted and its connections, powerup state and session tokens are cleared.
     *     Otherwise, player is removed and remaining room members are broadcasted
     * </p>
     * @param roomCode room identifier
     * @param playerId the player leaving the room
     */
    public void leaveRoom(String roomCode, PlayerId playerId) {
        Room room = getRoom(roomCode);

        if (room == null) {
            return;
        }
        if (room.getHost().getId().equals(playerId)) {
            roomRepository.deleteByRoomCode(new RoomCode(roomCode));
            connections.removeRoom(roomCode);
            powerupStates.removeRoom(roomCode);
            seekAndDestroyTargets.removeRoom(roomCode);
            tokenService.revokeRoomTokens(roomCode);
        } else {
            room.removePlayer(playerId);
            roomRepository.save(room);
            connections.removePlayer(roomCode, playerId);
            powerupStates.removePlayer(roomCode, playerId);
            seekAndDestroyTargets.removePlayer(roomCode, playerId);
            tokenService.revokePlayerTokens(roomCode,playerId.value());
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
