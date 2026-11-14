package com.softwareProject.game_map.application;

import java.security.SecureRandom;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.softwareProject.game_map.domain.model.HostAccount;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.repository.HostAccountRepository;

/** Signs hosts in by username, registering them the first time they create a room. */
@Service
@Transactional
public class HostAccountService {

    // Ids go to the browser as JSON numbers, so they must stay within Number.MAX_SAFE_INTEGER.
    private static final long MAX_SAFE_ID = (1L << 53) - 1;
    private static final SecureRandom secureRandom = new SecureRandom();

    private final HostAccountRepository hostAccounts;

    public HostAccountService(HostAccountRepository hostAccounts) {
        this.hostAccounts = hostAccounts;
    }

    /** The account for this username, created on first use. */
    public HostAccount signIn(String username) {
        String normalized = HostAccount.normalizeUsername(username);

        return hostAccounts.findByUsername(normalized)
                .orElseGet(() -> hostAccounts.save(new HostAccount(newHostId(), normalized)));
    }

    // Random rather than sequential so host ids can't be guessed to read someone else's presets.
    private PlayerId newHostId() {
        PlayerId id;
        do {
            id = new PlayerId(secureRandom.nextLong(1, MAX_SAFE_ID + 1));
        } while (hostAccounts.existsById(id));
        return id;
    }
}
