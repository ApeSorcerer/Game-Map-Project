package com.softwareProject.vantage.domain.repository;

import com.softwareProject.vantage.domain.model.Room;
import com.softwareProject.vantage.domain.model.RoomCode;

import java.util.Optional;

public interface RoomRepository {

    void save(Room room);

    Optional<Room> findByRoomCode(RoomCode roomCode);

    boolean existsByRoomCode(RoomCode roomCode);

    void deleteByRoomCode(RoomCode roomCode);
}