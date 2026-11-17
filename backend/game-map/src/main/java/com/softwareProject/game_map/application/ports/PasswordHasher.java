package com.softwareProject.game_map.application.ports;

import com.softwareProject.game_map.domain.model.PasswordHash;

/** Turns passwords into slow, salted one-way hashes and checks passwords against them. */
public interface PasswordHasher {

    PasswordHash hash(String password);

    boolean matches(String password, PasswordHash hash);
}
