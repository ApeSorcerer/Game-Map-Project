package com.softwareProject.vantage.adapters.persistence;

import java.util.Locale;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

import com.softwareProject.vantage.adapters.persistence.entities.HostAccountJpaEntity;
import com.softwareProject.vantage.adapters.persistence.mapper.HostAccountPersistenceMapper;
import com.softwareProject.vantage.application.exceptions.UsernameTakenException;
import com.softwareProject.vantage.domain.model.HostAccount;
import com.softwareProject.vantage.domain.model.PlayerId;
import com.softwareProject.vantage.domain.repository.HostAccountRepository;

/**
 * {@link HostAccountRepository} backed by JPA.
 * <p>
 * The database's unique constraint on usernames is the final guard against two hosts registering the same name at
 * once; {@link #save(HostAccount)} turns a violation of it into a {@link UsernameTakenException}.
 */
@Repository
public class JpaHostAccountRepository implements HostAccountRepository {

    private static final String USERNAME_CONSTRAINT = HostAccountJpaEntity.USERNAME_CONSTRAINT.toLowerCase(Locale.ROOT);

    private final SpringDataHostAccountRepository jpaRepository;
    private final HostAccountPersistenceMapper mapper;

    /**
     * Creates the repository.
     *
     * @param jpaRepository the Spring Data repository for account rows
     * @param mapper        converts between accounts and their rows
     */
    public JpaHostAccountRepository(SpringDataHostAccountRepository jpaRepository,
                                    HostAccountPersistenceMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The account is flushed straight away, so a duplicate username is caught here rather than at commit.
     *
     * @throws UsernameTakenException if another account already has the username
     */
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
