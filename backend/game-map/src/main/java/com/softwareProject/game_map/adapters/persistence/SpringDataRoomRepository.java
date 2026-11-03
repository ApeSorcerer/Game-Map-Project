package com.softwareProject.game_map.adapters.persistence;

import com.softwareProject.game_map.adapters.persistence.entities.RoomJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SpringDataRoomRepository extends JpaRepository<RoomJpaEntity, String> {

    Optional<RoomJpaEntity> findByRoomCode(String roomCode);

    boolean existsByRoomCode(String roomCode);

    void deleteByRoomCode(String roomCode);
}
