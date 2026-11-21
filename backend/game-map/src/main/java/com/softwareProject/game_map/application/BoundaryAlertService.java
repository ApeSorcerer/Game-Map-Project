package com.softwareProject.game_map.application;

import com.softwareProject.game_map.domain.model.BoundaryZone;
import com.softwareProject.game_map.domain.model.GameBoundary;
import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.PlayerBoundaryState;
import com.softwareProject.game_map.domain.model.PlayerId;

import org.springframework.stereotype.Service;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

//Keeps track of where every player is, releative to the boundary.
// and if they have been "OUT" long enough to be revealed.
// memory for PlayerBoundaryState

@Service
public class BoundaryAlertService {
    // maps roomCode -> (playerID mapped to their last boundaryState)
    // concurrentHashMap because spring handles websocket messages on serveral
    // threads at once, two locations can be written at same time.
    private final Map<String, Map<PlayerId, PlayerBoundaryState>> states = new ConcurrentHashMap<>();

    // updates a player's state from a new location. 
    // returns a change object (record) which the caller,
    // can then call .zoneChanged() or .revealChanged() on.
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

    public record Change(PlayerBoundaryState before, PlayerBoundaryState after) {
        // True if they moved into a different zone
        public boolean zoneChanged() {
            return before.zone() != after.zone();
        }
        // true if they were just revealed, or hidden again
        public boolean revealChanged() {
            return before.revealed() != after.revealed();
        }
    }

    // Returns true if players status is revealed.
    public boolean isRevealed(String roomCode, PlayerId playerId) {
        Map<PlayerId, PlayerBoundaryState> roomStates = states.get(roomCode);
        if (roomStates == null) return false;
        PlayerBoundaryState state = roomStates.get(playerId);
        return state != null && state.revealed();
    }

    // forgets about a room when game ends
    public void clearRoom(String roomCode) {
        states.remove(roomCode);
    }

}
