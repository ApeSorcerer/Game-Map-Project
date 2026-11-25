package com.softwareProject.vantage.adapters.persistence;

import com.softwareProject.vantage.adapters.persistence.entities.RoomJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SpringDataRoomRepository extends JpaRepository<RoomJpaEntity, String> {

    Optional<RoomJpaEntity> findByRoomCode(String roomCode);

    boolean existsByRoomCode(String roomCode);

    void deleteByRoomCode(String roomCode);
}
