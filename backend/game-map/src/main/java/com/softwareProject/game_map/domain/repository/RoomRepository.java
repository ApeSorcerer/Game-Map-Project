package com.softwareProject.game_map.domain.repository;

import com.softwareProject.game_map.domain.model.Room;
import com.softwareProject.game_map.domain.model.RoomCode;

import java.util.Optional;

public interface RoomRepository {

    void save(Room room);

    Optional<Room> findByRoomCode(RoomCode roomCode);

    boolean existsByRoomCode(RoomCode roomCode);

    void deleteByRoomCode(RoomCode roomCode);
}