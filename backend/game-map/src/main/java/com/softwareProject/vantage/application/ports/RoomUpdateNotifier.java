package com.softwareProject.vantage.application.ports;

import com.softwareProject.vantage.domain.model.Room;

public interface RoomUpdateNotifier {
    void notifyRoomUpdated(String roomCode, Room room);
    void notifyGameEnded(String roomCode, Room room);
}
