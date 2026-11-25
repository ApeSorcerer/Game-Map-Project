package com.softwareProject.vantage.adapters.persistence.mapper;

import org.springframework.stereotype.Component;

import com.softwareProject.vantage.adapters.persistence.entities.HostAccountJpaEntity;
import com.softwareProject.vantage.domain.model.HostAccount;
import com.softwareProject.vantage.domain.model.PasswordHash;
import com.softwareProject.vantage.domain.model.PlayerId;

/** Converts host accounts between domain objects and persistence entities. */
@Component
public class HostAccountPersistenceMapper {

    /**
     * Converts a host account to its persistence entity.
     *
     * @param account the host account
     * @return the entity, with no password hash if the account is unclaimed
     */
    public HostAccountJpaEntity toEntity(HostAccount account) {
        HostAccountJpaEntity entity = new HostAccountJpaEntity();
        entity.setId(account.getId().value());
        entity.setUsername(account.getUsername());
        entity.setPasswordHash(account.getPasswordHash().map(PasswordHash::value).orElse(null));
        return entity;
    }

    /**
     * Rebuilds a host account from its persistence entity. A row with no password hash becomes an unclaimed
     * account.
     *
     * @param entity the stored account
     * @return the host account
     */
    public HostAccount toDomain(HostAccountJpaEntity entity) {
        PlayerId id = new PlayerId(entity.getId());
        String hash = entity.getPasswordHash();
        return hash == null || hash.isBlank()
                ? HostAccount.unclaimed(id, entity.getUsername())
                : HostAccount.registered(id, entity.getUsername(), new PasswordHash(hash));
    }
}
