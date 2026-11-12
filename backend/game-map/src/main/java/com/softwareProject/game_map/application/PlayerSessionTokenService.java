package com.softwareProject.game_map.application;
import com.softwareProject.game_map.domain.model.PlayerId;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PlayerSessionTokenService {
    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, PlayerIdentity> tokens = new ConcurrentHashMap<>();

    public String createToken(String roomCode, long playerId) {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.put(token, new PlayerIdentity(roomCode, playerId));
        return token;
    }

    public PlayerIdentity validateToken(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Missing session token");
        }
        PlayerIdentity identity = tokens.get(token);
        if (identity == null) {
            throw new IllegalArgumentException("Invalid session token");
        }
        return identity;
    }

    public void revokeToken(String token) {
        tokens.remove(token);
    }
    public void revokePlayerTokens(String roomCode, long playerId) {
        tokens.entrySet().removeIf(entry ->
                entry.getValue().roomCode().equals(roomCode)
                        && entry.getValue().playerId() == playerId
        );
    }
    public void revokeRoomTokens(String roomCode) {
        tokens.entrySet().removeIf(entry ->
                entry.getValue().roomCode().equals(roomCode)
        );
    }
    public record PlayerIdentity(String roomCode, long playerId){}
}


