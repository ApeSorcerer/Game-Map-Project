package com.softwareProject.game_map.application.ports;

import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.model.storm.StormSegment;
import com.softwareProject.game_map.domain.model.storm.StormStatus;

// Storm messages to clients (STORM_STATE, STORM_STATUS). Delivery is best effort:
// a failed send is logged, never thrown, so it can't stop the storm's timer or a location update.
public interface StormNotificationPort {

    // the storm's current segment, to everyone in the room
    void stormState(String roomCode, StormSegment segment, int totalPhases, long serverNow);

    // the storm's current segment, to one player catching up
    void stormStateTo(String roomCode, PlayerId playerId, StormSegment segment, int totalPhases, long serverNow);

    // whether a player is in the storm and the way back, to that player
    void stormStatus(String roomCode, PlayerId playerId, StormStatus status);
}
