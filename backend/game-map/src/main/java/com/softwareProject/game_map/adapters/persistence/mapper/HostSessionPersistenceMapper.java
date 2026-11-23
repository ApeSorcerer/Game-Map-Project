package com.softwareProject.game_map.adapters.persistence.mapper;

import org.springframework.stereotype.Component;

import com.softwareProject.game_map.adapters.persistence.entities.HostSessionJpaEntity;
import com.softwareProject.game_map.domain.model.HostSession;
import com.softwareProject.game_map.domain.model.PlayerId;

/** Converts host sessions between domain objects and persistence entities. */
@Component
public class HostSessionPersistenceMapper {

    /**
     * Converts a host session to its persistence entity.
     *
     * @param session the host session
     * @return the entity
     */
    public HostSessionJpaEntity toEntity(HostSession session) {
        HostSessionJpaEntity entity = new HostSessionJpaEntity();
        entity.setTokenHash(session.getTokenHash());
        entity.setHostId(session.getHostId().value());
        entity.setExpiresAt(session.getExpiresAt());
        return entity;
    }

    /**
     * Rebuilds a host session from its persistence entity.
     *
     * @param entity the stored session
     * @return the host session
     */
    public HostSession toDomain(HostSessionJpaEntity entity) {
        return new HostSession(entity.getTokenHash(), new PlayerId(entity.getHostId()), entity.getExpiresAt());
    }
}
