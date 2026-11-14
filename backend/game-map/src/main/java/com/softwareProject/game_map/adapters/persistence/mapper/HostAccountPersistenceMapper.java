package com.softwareProject.game_map.adapters.persistence.mapper;

import org.springframework.stereotype.Component;

import com.softwareProject.game_map.adapters.persistence.entities.HostAccountJpaEntity;
import com.softwareProject.game_map.domain.model.HostAccount;
import com.softwareProject.game_map.domain.model.PlayerId;

@Component
public class HostAccountPersistenceMapper {

    public HostAccountJpaEntity toEntity(HostAccount account) {
        HostAccountJpaEntity entity = new HostAccountJpaEntity();
        entity.setId(account.getId().value());
        entity.setUsername(account.getUsername());
        return entity;
    }

    public HostAccount toDomain(HostAccountJpaEntity entity) {
        return new HostAccount(new PlayerId(entity.getId()), entity.getUsername());
    }
}
