package com.softwareProject.game_map.service;

import com.softwareProject.game_map.model.GameSessionRepository;
import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.model.RoomCode;
import com.softwareProject.game_map.service.persistence.RoomJpaEntity;
import com.softwareProject.game_map.service.persistence.RoomPersistenceMapper;
import com.softwareProject.game_map.service.persistence.SpringDataRoomRepository;

import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class JpaGameSessionRepository implements GameSessionRepository {

    private final SpringDataRoomRepository jpaRepository;
    private final RoomPersistenceMapper mapper;

    public JpaGameSessionRepository(SpringDataRoomRepository jpaRepository, RoomPersistenceMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public void save(Room room) {
        RoomJpaEntity entity = mapper.toEntity(room);
        jpaRepository.save(entity);
    }

    @Override
    public Optional<Room> findByRoomCode(RoomCode roomCode) {
        return jpaRepository.findByRoomCode(roomCode.getCode()).map(mapper::toDomain);
    }

    @Override
    public boolean existsByRoomCode(RoomCode roomCode) {
        return jpaRepository.existsByRoomCode(roomCode.getCode());
    }

    @Override
    public void deleteByRoomCode(RoomCode roomCode) {
        jpaRepository.deleteByRoomCode(roomCode.getCode());
    }
}