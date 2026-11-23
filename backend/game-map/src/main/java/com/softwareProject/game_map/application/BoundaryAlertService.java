package com.softwareProject.game_map.application;

import com.softwareProject.game_map.domain.model.BoundaryZone;
import com.softwareProject.game_map.domain.model.GameBoundary;
import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.PlayerBoundaryState;
import com.softwareProject.game_map.domain.model.PlayerId;

import org.springframework.stereotype.Service;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 
 * Tracks where every play is relative to the boundary during the game,
 * and if they should be revealed.
 * <p> 
 * {@code GameWebSocketHandler} calls {@link #update} on every location update and uses
 * the returned {@link Change} to decide which border alert to send. {@code LocationVisibilityService}
 * calls {@link #isRevealed} to show revealed players, to everyone.  Spring creates one shared instance,
 * so both can see the same state.  State is kept in memory, one per entry per player per room. 
 */
@Service
public class BoundaryAlertService {
    // maps roomCode -> (playerID mapped to their last boundaryState)
    // concurrentHashMap because spring handles websocket messages on serveral
    // threads at once, two locations can be written at same time.
    private final Map<String, Map<PlayerId, PlayerBoundaryState>> states = new ConcurrentHashMap<>();

    /** Create an empty service; spring creates a single instance. */
    public BoundaryAlertService() {

    }

    /**
     * Updates a players boundary state from a new location.
     * 
     * @param roomCode the room the player is in.
     * @param playerId the player who sent the location.
     * @param boundary the current play area, or {@code null} no boundary.
     * @param location the players new location.
     * @param nowMillis when the location was received in milliseconds since epoch.
     * @return the players state before and after the update
     */
    public Change update(String roomCode, PlayerId playerId, GameBoundary boundary,
                        GeoPoint location, long nowMillis) {
        // refers to inner map <players, playerBoundaryState>
        Map<PlayerId, PlayerBoundaryState> roomStates = states
            .computeIfAbsent(roomCode, code -> new ConcurrentHashMap<>());

        // get this players last state or starting state (for first update).
        PlayerBoundaryState before = roomStates.getOrDefault(playerId, PlayerBoundaryState.initial());

        // works out new BoundaryState
        PlayerBoundaryState after = before.next(BoundaryZone.of(boundary, location), nowMillis);

        // save new state for player
        roomStates.put(playerId, after);

        // report change fo any potential messages
        return new Change(before, after);
    }

    /**
     * A players boundary state before and after one update, used to decide which
     * message to send.
     * 
     * @param before the state before the update.
     * @param after the state after the update.
     */
    public record Change(PlayerBoundaryState before, PlayerBoundaryState after) {
        /**
         * Checks wether the player moved into a different zone.
         * @return {@code true} if the zone changed.
         */
        public boolean zoneChanged() {
            return before.zone() != after.zone();
        }
        /**
         * Checks wether the player was just revealed or hidden.
         * @return {@code true} if the revealed status changed either way.
         */
        public boolean revealChanged() {
            return before.revealed() != after.revealed();
        }
    }

    /** 
     * Checks wether a player has been outside boundary long enough to be revealed.
     * 
     * @param roomCode the room the player is in
     * @param playerId the player to check
     * @return {@code true} if the player is currently revealed, {@code false} is they are not or havent sent a location yet.
     */
    public boolean isRevealed(String roomCode, PlayerId playerId) {
        Map<PlayerId, PlayerBoundaryState> roomStates = states.get(roomCode);
        if (roomStates == null) return false;
        PlayerBoundaryState state = roomStates.get(playerId);
        return state != null && state.revealed();
    }

    /**
     * Forgets players state for a room when a game is ended.
     * 
     * @param roomCode the room to clear.
     */
    public void clearRoom(String roomCode) {
        states.remove(roomCode);
    }

}
