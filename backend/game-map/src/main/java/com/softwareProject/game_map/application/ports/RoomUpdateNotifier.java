package com.softwareProject.game_map.application.ports;

import com.softwareProject.game_map.domain.model.Room;

public interface RoomUpdateNotifier {
    void notifyRoomUpdated(String roomCode, Room room);
    void notifyGameEnded(String roomCode, Room room);
}
