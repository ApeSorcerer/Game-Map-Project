package com.softwareProject.game_map.adapters.persistence;

import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.softwareProject.game_map.adapters.persistence.mapper.HostAccountPersistenceMapper;
import com.softwareProject.game_map.domain.model.HostAccount;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.repository.HostAccountRepository;

@Repository
public class JpaHostAccountRepository implements HostAccountRepository {

    private final SpringDataHostAccountRepository jpaRepository;
    private final HostAccountPersistenceMapper mapper;

    public JpaHostAccountRepository(SpringDataHostAccountRepository jpaRepository,
                                    HostAccountPersistenceMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public HostAccount save(HostAccount account) {
        return mapper.toDomain(jpaRepository.save(mapper.toEntity(account)));
    }

    @Override
    public Optional<HostAccount> findByUsername(String username) {
        return jpaRepository.findByUsername(username).map(mapper::toDomain);
    }

    @Override
    public Optional<HostAccount> findById(PlayerId id) {
        return jpaRepository.findById(id.value()).map(mapper::toDomain);
    }

    @Override
    public boolean existsById(PlayerId id) {
        return jpaRepository.existsById(id.value());
    }
}
