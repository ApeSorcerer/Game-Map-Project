package com.softwareProject.vantage;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.softwareProject.vantage.application.PlayerSessionTokenService;
class PlayerSessionTokenServiceTest {

    private final PlayerSessionTokenService service =
            new PlayerSessionTokenService();
    @Test
    void checkUniqueTokens() {
        String token1 = service.createToken("123456", 1L);
        String token2 = service.createToken("123456", 1L);

        assertNotEquals(token1, token2);
    }
    @Test
    void checkCorrectTokenValidation() {
        String token = service.createToken("123456", 5L);

        var identity = service.validateToken(token);

        assertEquals("123456", identity.roomCode());
        assertEquals(5L, identity.playerId());
    }
    @Test
    void checkInvalidTokenValidation() {
        assertThrows(IllegalArgumentException.class,
                () -> service.validateToken("invalid-token"));
    }
    @Test
    void checkRevokedTokenValidity() {
        String token = service.createToken("123456", 1L);

        service.revokeToken(token);

        assertThrows(IllegalArgumentException.class,
                () -> service.validateToken(token));
    }
}