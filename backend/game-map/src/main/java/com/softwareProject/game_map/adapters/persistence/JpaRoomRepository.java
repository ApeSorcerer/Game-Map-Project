package com.softwareProject.game_map.adapters.persistence;

import com.softwareProject.game_map.domain.repository.RoomRepository;
import com.softwareProject.game_map.domain.model.Room;
import com.softwareProject.game_map.domain.model.RoomCode;
import com.softwareProject.game_map.adapters.persistence.entities.RoomJpaEntity;
import com.softwareProject.game_map.adapters.persistence.mapper.RoomPersistenceMapper;
import com.softwareProject.game_map.domain.repository.SpringDataRoomRepository;

import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class JpaRoomRepository implements RoomRepository {

    private final SpringDataRoomRepository jpaRepository;
    private final RoomPersistenceMapper mapper;

    public JpaRoomRepository(SpringDataRoomRepository jpaRepository, RoomPersistenceMapper mapper) {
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