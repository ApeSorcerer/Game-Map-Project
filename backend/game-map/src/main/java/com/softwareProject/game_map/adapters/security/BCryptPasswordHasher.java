package com.softwareProject.game_map.adapters.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import com.softwareProject.game_map.application.ports.PasswordHasher;
import com.softwareProject.game_map.domain.model.PasswordHash;

/**
 * {@link PasswordHasher} using BCrypt, which salts every hash and is deliberately slow, so stolen hashes are hard
 * to crack. BCrypt only reads the first 72 bytes of a password, which is why {@code HostAccount.MAX_PASSWORD_BYTES}
 * caps password length.
 */
@Component
public class BCryptPasswordHasher implements PasswordHasher {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Override
    public PasswordHash hash(String password) {
        return new PasswordHash(encoder.encode(password));
    }

    @Override
    public boolean matches(String password, PasswordHash hash) {
        return encoder.matches(password, hash.value());
    }
}
