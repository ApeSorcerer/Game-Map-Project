package com.softwareProject.game_map.domain.repository;

import java.util.Optional;

import com.softwareProject.game_map.domain.model.HostAccount;
import com.softwareProject.game_map.domain.model.PlayerId;

public interface HostAccountRepository {

    HostAccount save(HostAccount account);

    /** @param username an already normalised username, see {@link HostAccount#normalizeUsername} */
    Optional<HostAccount> findByUsername(String username);

    Optional<HostAccount> findById(PlayerId id);

    boolean existsById(PlayerId id);
}
