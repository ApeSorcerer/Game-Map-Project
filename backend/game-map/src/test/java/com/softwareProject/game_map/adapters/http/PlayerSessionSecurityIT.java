package com.softwareProject.game_map.adapters.http;

import com.jayway.jsonpath.JsonPath;
import com.softwareProject.game_map.application.PlayerSessionTokenService;
import com.softwareProject.game_map.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class PlayerSessionSecurityIT {
    @Autowired private MockMvc mvc;
    @Autowired private PlayerSessionTokenService tokens;

    private record Session(String code, long id, String token) {}

    private Session createRoom() throws Exception {
        long id = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        var response = mvc.perform(post("/rooms").contentType(MediaType.APPLICATION_JSON)
                        .content(("{\"name\":\"Host\",\"playerId\":%d}").formatted(id)))
                .andExpect(status().isOk()).andReturn().getResponse();
        return new Session(JsonPath.read(response.getContentAsString(), "$.roomCode"), id,
                response.getHeader("X-Player-Token"));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder join(
            String room, long id, String name) {
        return post("/rooms/{room}/join", room).contentType(MediaType.APPLICATION_JSON)
                .content(("{\"id\":%d,\"name\":\"%s\"}").formatted(id, name));
    }

    @Test
    void publicJoinCannotMintATokenForTheHostIdentity() throws Exception {
        Session host = createRoom();

        var response = mvc.perform(join(host.code(), host.id(), "Impersonator"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse();

        assertThat(response.getHeader("X-Player-Token")).isNull();
    }

    @Test
    void duplicatePlayerIdRequiresItsExistingTokenAndValidRejoinPreservesIdentity() throws Exception {
        Session host = createRoom();
        long guestId = host.id() + 1;
        var first = mvc.perform(join(host.code(), guestId, "Original"))
                .andExpect(status().isOk()).andReturn().getResponse();
        String token = first.getHeader("X-Player-Token");

        var rejected = mvc.perform(join(host.code(), guestId, "Attacker"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse();
        assertThat(rejected.getHeader("X-Player-Token")).isNull();

        var rejoined = mvc.perform(join(host.code(), guestId, "Changed").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse();
        assertThat(rejoined.getHeader("X-Player-Token")).isEqualTo(token);
        assertThat(JsonPath.<java.util.List<String>>read(rejoined.getContentAsString(),
                "$.players[?(@.id == " + guestId + ")].name")).containsExactly("Original");
    }

    @Test
    void revokedPlayerTokenCannotRejoin() throws Exception {
        Session host = createRoom();
        long guestId = host.id() + 1;
        var created = mvc.perform(join(host.code(), guestId, "Guest")).andExpect(status().isOk())
                .andReturn().getResponse();
        String token = created.getHeader("X-Player-Token");
        tokens.revokeToken(token);

        var rejected = mvc.perform(join(host.code(), guestId, "Guest").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized()).andReturn().getResponse();
        assertThat(rejected.getHeader("X-Player-Token")).isNull();
    }
}
