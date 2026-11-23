package com.softwareProject.vantage.application.ports;

import com.softwareProject.vantage.domain.model.PasswordHash;

/** Turns passwords into slow, salted one-way hashes and checks passwords against them. */
public interface PasswordHasher {

    PasswordHash hash(String password);

    boolean matches(String password, PasswordHash hash);
}
