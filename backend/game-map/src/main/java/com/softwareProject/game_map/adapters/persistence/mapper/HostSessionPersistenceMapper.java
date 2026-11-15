package com.softwareProject.game_map.adapters.persistence.mapper;

import org.springframework.stereotype.Component;

import com.softwareProject.game_map.adapters.persistence.entities.HostSessionJpaEntity;
import com.softwareProject.game_map.domain.model.HostSession;
import com.softwareProject.game_map.domain.model.PlayerId;

@Component
public class HostSessionPersistenceMapper {

    public HostSessionJpaEntity toEntity(HostSession session) {
        HostSessionJpaEntity entity = new HostSessionJpaEntity();
        entity.setTokenHash(session.getTokenHash());
        entity.setHostId(session.getHostId().value());
        entity.setExpiresAt(session.getExpiresAt());
        return entity;
    }

    public HostSession toDomain(HostSessionJpaEntity entity) {
        return new HostSession(entity.getTokenHash(), new PlayerId(entity.getHostId()), entity.getExpiresAt());
    }
}
