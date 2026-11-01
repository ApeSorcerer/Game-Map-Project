package com.softwareProject.game_map.model;

import java.util.Optional;

public interface GameSessionRepository {

    void save(Room room);

    Optional<Room> findByRoomCode(RoomCode roomCode);

    boolean existsByRoomCode(RoomCode roomCode);

    void deleteByRoomCode(RoomCode roomCode);
}