package com.softwareProject.game_map.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;

class HostSessionTest {

    @Test
    void aSessionExpiresAtItsExpiryTimeNotAfterIt() {
        Instant expiresAt = Instant.parse("2026-11-22T12:00:00Z");
        HostSession session = new HostSession("hash", new PlayerId(1), expiresAt);

        assertThat(session.isExpiredAt(expiresAt.minusNanos(1))).isFalse();
        assertThat(session.isExpiredAt(expiresAt)).isTrue();
    }
}
