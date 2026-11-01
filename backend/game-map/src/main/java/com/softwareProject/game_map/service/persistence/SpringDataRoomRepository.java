package com.softwareProject.game_map.service.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SpringDataRoomRepository extends JpaRepository<RoomJpaEntity, UUID> {

    Optional<RoomJpaEntity> findByRoomCode(String roomCode);

    boolean existsByRoomCode(String roomCode);

    void deleteByRoomCode(String roomCode);
}