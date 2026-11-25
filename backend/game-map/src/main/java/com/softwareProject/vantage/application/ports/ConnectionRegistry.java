package com.softwareProject.vantage.application.ports;

import com.softwareProject.vantage.domain.model.PlayerId;

public interface ConnectionRegistry {
    void removePlayer(String roomCode, PlayerId playerId);
    void removeRoom(String roomCode);
}
