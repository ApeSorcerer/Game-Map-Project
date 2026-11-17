package com.softwareProject.game_map.adapters.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.softwareProject.game_map.application.ports.SessionTokenGenerator;
import com.softwareProject.game_map.domain.model.GamePreset;
import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.HostAccount;
import com.softwareProject.game_map.domain.model.LocationVisibility;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.repository.GamePresetRepository;
import com.softwareProject.game_map.domain.repository.HostAccountRepository;
import com.softwareProject.game_map.support.HostApi;
import com.softwareProject.game_map.support.HostApi.SignedInHost;
import com.softwareProject.game_map.support.IntegrationTest;
import com.softwareProject.game_map.support.TestIds;

/** Host accounts and sign-in, end to end: HTTP, the service, BCrypt, token hashing and the database. */
@IntegrationTest
class HostAuthApiIntegrationTest {

    // Mirrors InMemoryLoginAttemptTracker.MAX_FAILURES, which is package-private to the security adapter.
    private static final int MAX_FAILURES = 5;

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private HostAccountRepository hostAccounts;
    @Autowired private GamePresetRepository presets;
    @Autowired private SessionTokenGenerator tokens;

    private HostApi hosts;

    @BeforeEach
    void setUp() {
        hosts = new HostApi(mvc);
    }

    @Test
    void registeringSignsTheNewHostInWithANormalisedUsername() throws Exception {
        String username = HostApi.uniqueUsername();

        SignedInHost host = SignedInHost.from(mvc.perform(hosts.registerRequest("  " + username.toUpperCase() + " ", HostApi.PASSWORD))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.host.username").value(username))
                .andReturn().getResponse().getContentAsString());

        // ids go to the browser as JSON numbers, so they must fit in Number.MAX_SAFE_INTEGER
        assertThat(host.id()).isBetween(1L, TestIds.MAX_SAFE_ID);

        mvc.perform(get("/api/hosts/me").header(HttpHeaders.AUTHORIZATION, host.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(host.id()))
                .andExpect(jsonPath("$.username").value(username));
    }

    @Test
    void neitherThePasswordNorTheTokenIsStoredInTheDatabase() throws Exception {
        SignedInHost host = hosts.register();

        String storedHash = jdbc.queryForObject(
                "select password_hash from host_accounts where id = ?", String.class, host.id());
        assertThat(storedHash).isNotEqualTo(HostApi.PASSWORD).startsWith("$2");

        String storedTokenHash = jdbc.queryForObject(
                "select token_hash from host_sessions where host_id = ?", String.class, host.id());
        assertThat(storedTokenHash).isNotEqualTo(host.token()).isEqualTo(tokens.hash(host.token()));
    }

    @Test
    void aTakenUsernameIsRejectedWhateverItsCase() throws Exception {
        String username = HostApi.uniqueUsername();
        hosts.register(username);

        mvc.perform(hosts.registerRequest(username.toUpperCase(), "a different password"))
                .andExpect(status().isConflict());

        assertThat(jdbc.queryForObject(
                "select count(*) from host_accounts where username = ?", Integer.class, username)).isEqualTo(1);
    }

    @Test
    void registeringAnAccountFromBeforePasswordsClaimsItWithItsPresets() throws Exception {
        String username = HostApi.uniqueUsername();
        PlayerId oldId = TestIds.randomHostId();
        hostAccounts.save(HostAccount.unclaimed(oldId, username));
        GameSettings settings = new GameSettings();
        settings.setLocationVisibility(LocationVisibility.EXACT);
        presets.save(new GamePreset(null, "Old favourite", oldId, settings));

        SignedInHost host = hosts.register(username);

        assertThat(host.id()).isEqualTo(oldId.value());
        mvc.perform(get("/api/presets").header(HttpHeaders.AUTHORIZATION, host.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem("Old favourite")));
    }

    @Test
    void aWrongPasswordAndAnUnknownUsernameFailTheSameWay() throws Exception {
        String username = HostApi.uniqueUsername();
        hosts.register(username);

        String wrongPassword = mvc.perform(hosts.loginRequest(username, "wrong password"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andReturn().getResponse().getContentAsString();
        String unknownUser = mvc.perform(hosts.loginRequest(HostApi.uniqueUsername(), "wrong password"))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(unknownUser).isEqualTo(wrongPassword);
    }

    @Test
    void tooManyWrongPasswordsLockThatClientOutButNotTheRealHost() throws Exception {
        String username = HostApi.uniqueUsername();
        hosts.register(username);
        HostApi guesser = new HostApi(mvc);
        for (int i = 0; i < MAX_FAILURES; i++) {
            mvc.perform(guesser.loginRequest(username, "guess " + i)).andExpect(status().isUnauthorized());
        }

        mvc.perform(guesser.loginRequest(username, HostApi.PASSWORD)).andExpect(status().isTooManyRequests());

        hosts.login(username);
    }

    @Test
    void hostOnlyEndpointsNeedAValidBearerToken() throws Exception {
        SignedInHost host = hosts.register();

        mvc.perform(get("/api/hosts/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/hosts/me").header(HttpHeaders.AUTHORIZATION, "Basic " + host.token()))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/hosts/me").header(HttpHeaders.AUTHORIZATION, HostApi.bearer("not-a-real-token")))
                .andExpect(status().isUnauthorized());
        // knowing a host's id is not enough
        mvc.perform(get("/api/hosts/me").header(HttpHeaders.AUTHORIZATION, HostApi.bearer(String.valueOf(host.id()))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void signingOutEndsOnlyThatBrowsersSignIn() throws Exception {
        String username = HostApi.uniqueUsername();
        SignedInHost firstBrowser = hosts.register(username);
        SignedInHost secondBrowser = hosts.login(username);

        mvc.perform(post("/api/hosts/logout").header(HttpHeaders.AUTHORIZATION, firstBrowser.authorization()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/hosts/me").header(HttpHeaders.AUTHORIZATION, firstBrowser.authorization()))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/hosts/me").header(HttpHeaders.AUTHORIZATION, secondBrowser.authorization()))
                .andExpect(status().isOk());
    }
}
