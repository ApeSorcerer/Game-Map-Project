package com.softwareProject.game_map.adapters.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import com.softwareProject.game_map.domain.model.HostAccount;
import com.softwareProject.game_map.domain.model.HostSession;
import com.softwareProject.game_map.domain.model.PasswordHash;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.repository.HostAccountRepository;
import com.softwareProject.game_map.domain.repository.HostSessionRepository;
import com.softwareProject.game_map.support.HostApi;
import com.softwareProject.game_map.support.IntegrationTest;
import com.softwareProject.game_map.support.TestIds;

@IntegrationTest
@Transactional
class JpaHostSessionRepositoryIntegrationTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    @Autowired private HostSessionRepository sessions;
    @Autowired private HostAccountRepository accounts;

    // The derived delete query is easy to get subtly wrong (wrong host, < instead of <=), so check it against a real database.
    @Test
    void deletingExpiredSessionsOnlyTouchesThatHostsExpiredOnes() {
        PlayerId host = saveHost();
        PlayerId otherHost = saveHost();
        String expired = save(host, NOW.minusSeconds(1));
        String expiringNow = save(host, NOW);
        String live = save(host, NOW.plusSeconds(1));
        String otherHostsExpired = save(otherHost, NOW.minusSeconds(1));

        sessions.deleteExpired(host, NOW);

        assertThat(sessions.findByTokenHash(expired)).isEmpty();
        assertThat(sessions.findByTokenHash(expiringNow)).as("a session expiring exactly now is expired").isEmpty();
        assertThat(sessions.findByTokenHash(live)).isPresent();
        assertThat(sessions.findByTokenHash(otherHostsExpired)).isPresent();
    }

    private String save(PlayerId owner, Instant expiresAt) {
        String hash = UUID.randomUUID().toString().replace("-", "");
        sessions.save(new HostSession(hash, owner, expiresAt));
        return hash;
    }

    private PlayerId saveHost() {
        PlayerId id = TestIds.randomHostId();
        accounts.save(HostAccount.registered(id, HostApi.uniqueUsername(), new PasswordHash("hash")));
        return id;
    }
}
