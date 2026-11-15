package com.softwareProject.game_map.adapters.persistence.mapper;

import org.springframework.stereotype.Component;

import com.softwareProject.game_map.adapters.persistence.entities.HostAccountJpaEntity;
import com.softwareProject.game_map.domain.model.HostAccount;
import com.softwareProject.game_map.domain.model.PasswordHash;
import com.softwareProject.game_map.domain.model.PlayerId;

@Component
public class HostAccountPersistenceMapper {

    public HostAccountJpaEntity toEntity(HostAccount account) {
        HostAccountJpaEntity entity = new HostAccountJpaEntity();
        entity.setId(account.getId().value());
        entity.setUsername(account.getUsername());
        entity.setPasswordHash(account.getPasswordHash().map(PasswordHash::value).orElse(null));
        return entity;
    }

    public HostAccount toDomain(HostAccountJpaEntity entity) {
        PlayerId id = new PlayerId(entity.getId());
        String hash = entity.getPasswordHash();
        return hash == null || hash.isBlank()
                ? HostAccount.unclaimed(id, entity.getUsername())
                : HostAccount.registered(id, entity.getUsername(), new PasswordHash(hash));
    }
}
