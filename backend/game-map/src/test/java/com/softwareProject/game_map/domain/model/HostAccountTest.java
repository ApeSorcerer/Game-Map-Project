package com.softwareProject.game_map.domain.model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HostAccountTest {

    private static final PasswordHash HASH = new PasswordHash("hash");

    @Test
    void passwordsMustBeLongEnoughButFitTheHash() {
        assertThrows(IllegalArgumentException.class, () -> HostAccount.validateNewPassword(null));
        assertThrows(IllegalArgumentException.class, () -> HostAccount.validateNewPassword("1234567"));
        assertThrows(IllegalArgumentException.class, () -> HostAccount.validateNewPassword("        "));
        assertThrows(IllegalArgumentException.class, () -> HostAccount.validateNewPassword("a".repeat(73)));
        // 24 three-byte characters is 72 bytes, right at the limit
        assertDoesNotThrow(() -> HostAccount.validateNewPassword("€".repeat(24)));
        assertThrows(IllegalArgumentException.class, () -> HostAccount.validateNewPassword("€".repeat(25)));
        assertDoesNotThrow(() -> HostAccount.validateNewPassword("12345678"));
    }

    @Test
    void registeredAccountsNeedAPasswordHash() {
        assertThrows(IllegalArgumentException.class, () -> HostAccount.registered(new PlayerId(1), "alex", null));
    }

    @Test
    void anUnclaimedAccountCanBeClaimedOnce() {
        HostAccount unclaimed = HostAccount.unclaimed(new PlayerId(1), "Alex");
        assertFalse(unclaimed.isClaimed());

        HostAccount claimed = unclaimed.claim(HASH);

        assertTrue(claimed.isClaimed());
        assertEquals(unclaimed.getId(), claimed.getId());
        assertEquals("alex", claimed.getUsername());
        assertThrows(IllegalStateException.class, () -> claimed.claim(HASH));
    }

    @Test
    void passwordHashesStayOutOfToString() {
        assertFalse(new PasswordHash("secret-hash").toString().contains("secret-hash"));
    }
}
