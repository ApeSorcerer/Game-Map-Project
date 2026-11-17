package com.softwareProject.game_map.adapters.persistence;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import com.softwareProject.game_map.application.UsernameTakenException;
import com.softwareProject.game_map.domain.model.HostAccount;
import com.softwareProject.game_map.domain.model.PasswordHash;
import com.softwareProject.game_map.domain.repository.HostAccountRepository;
import com.softwareProject.game_map.support.HostApi;
import com.softwareProject.game_map.support.IntegrationTest;
import com.softwareProject.game_map.support.TestIds;

@IntegrationTest
@Transactional
class JpaHostAccountRepositoryIntegrationTest {

    private static final PasswordHash HASH = new PasswordHash("hash");

    @Autowired private HostAccountRepository accounts;

    // The service checks for a taken username first; this is the database backstop for two registrations racing.
    @Test
    void aSecondAccountWithTheSameUsernameIsReportedAsTaken() {
        String username = HostApi.uniqueUsername();
        accounts.save(HostAccount.registered(TestIds.randomHostId(), username, HASH));

        assertThatThrownBy(() -> accounts.save(HostAccount.registered(TestIds.randomHostId(), username, HASH)))
                .isInstanceOf(UsernameTakenException.class);
    }
}
