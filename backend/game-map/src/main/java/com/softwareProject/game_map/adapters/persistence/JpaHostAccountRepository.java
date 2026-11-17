package com.softwareProject.game_map.adapters.persistence;

import java.util.Locale;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

import com.softwareProject.game_map.adapters.persistence.entities.HostAccountJpaEntity;
import com.softwareProject.game_map.adapters.persistence.mapper.HostAccountPersistenceMapper;
import com.softwareProject.game_map.application.UsernameTakenException;
import com.softwareProject.game_map.domain.model.HostAccount;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.repository.HostAccountRepository;

@Repository
public class JpaHostAccountRepository implements HostAccountRepository {

    private static final String USERNAME_CONSTRAINT = HostAccountJpaEntity.USERNAME_CONSTRAINT.toLowerCase(Locale.ROOT);

    private final SpringDataHostAccountRepository jpaRepository;
    private final HostAccountPersistenceMapper mapper;

    public JpaHostAccountRepository(SpringDataHostAccountRepository jpaRepository,
                                    HostAccountPersistenceMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public HostAccount save(HostAccount account) {
        try {
            return mapper.toDomain(jpaRepository.saveAndFlush(mapper.toEntity(account)));
        } catch (DataIntegrityViolationException violation) {
            if (isUsernameConflict(violation)) {
                throw new UsernameTakenException();
            }
            throw violation;
        }
    }

    private static boolean isUsernameConflict(DataIntegrityViolationException violation) {
        String message = violation.getMostSpecificCause().getMessage();
        return message != null && message.toLowerCase(Locale.ROOT).contains(USERNAME_CONSTRAINT);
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
