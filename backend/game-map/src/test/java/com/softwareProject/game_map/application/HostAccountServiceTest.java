package com.softwareProject.game_map.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.softwareProject.game_map.application.ports.LoginAttemptTracker;
import com.softwareProject.game_map.application.ports.PasswordHasher;
import com.softwareProject.game_map.application.ports.SessionTokenGenerator;
import com.softwareProject.game_map.domain.model.HostAccount;
import com.softwareProject.game_map.domain.model.HostSession;
import com.softwareProject.game_map.domain.model.PasswordHash;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.repository.HostAccountRepository;
import com.softwareProject.game_map.domain.repository.HostSessionRepository;

class HostAccountServiceTest {

    private static final String PASSWORD = "correct horse";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-11-15T12:00:00Z"));
    private final FakeHostAccounts accounts = new FakeHostAccounts();
    private final FakeSessions sessions = new FakeSessions();
    private final FakeLoginAttempts loginAttempts = new FakeLoginAttempts();
    private HostAccountService service;

    @BeforeEach
    void setUp() {
        service = new HostAccountService(accounts, sessions, new FakeHasher(), new FakeTokens(), loginAttempts, clock);
    }

    @Test
    void registerSignsTheNewHostIn() {
        HostSignIn signIn = service.register("Alex ", PASSWORD);

        assertEquals("alex", signIn.account().getUsername());
        assertEquals(signIn.account().getId(), service.authenticate(signIn.token()).getId());
    }

    @Test
    void registerRejectsATakenUsernameWhateverItsCase() {
        service.register("alex", PASSWORD);

        assertThrows(UsernameTakenException.class, () -> service.register("ALEX", "another password"));
    }

    @Test
    void registerRejectsAShortPassword() {
        assertThrows(IllegalArgumentException.class, () -> service.register("alex", "short"));
    }

    @Test
    void registerClaimsAnAccountFromBeforePasswordsKeepingItsId() {
        PlayerId oldId = new PlayerId(42);
        accounts.save(HostAccount.unclaimed(oldId, "alex"));

        HostSignIn signIn = service.register("alex", PASSWORD);

        assertEquals(oldId, signIn.account().getId());
        assertTrue(signIn.account().isClaimed());
    }

    @Test
    void loginWithTheRightPasswordGivesANewToken() {
        HostSignIn registered = service.register("alex", PASSWORD);

        HostSignIn loggedIn = service.login("Alex", PASSWORD);

        assertEquals(registered.account().getId(), loggedIn.account().getId());
        assertNotEquals(registered.token(), loggedIn.token());
    }

    @Test
    void loginWithTheWrongPasswordFails() {
        service.register("alex", PASSWORD);

        assertThrows(HostAuthenticationException.class, () -> service.login("alex", "wrong password"));
        assertEquals(1, loginAttempts.failures("alex"));
    }

    @Test
    void loginToAnUnknownOrUnclaimedUsernameFailsTheSameWay() {
        accounts.save(HostAccount.unclaimed(new PlayerId(42), "old"));

        assertThrows(HostAuthenticationException.class, () -> service.login("nobody", PASSWORD));
        assertThrows(HostAuthenticationException.class, () -> service.login("old", PASSWORD));
    }

    @Test
    void loginIsRefusedWhileLockedOutEvenWithTheRightPassword() {
        service.register("alex", PASSWORD);
        loginAttempts.lock("alex");

        assertThrows(TooManyLoginAttemptsException.class, () -> service.login("alex", PASSWORD));
    }

    @Test
    void knowingTheHostIdIsNotEnough() {
        HostSignIn signIn = service.register("alex", PASSWORD);

        assertThrows(HostAuthenticationException.class,
                () -> service.authenticate(String.valueOf(signIn.account().getId().value())));
        assertThrows(HostAuthenticationException.class, () -> service.authenticate(null));
    }

    @Test
    void tokensStopWorkingWhenTheyExpire() {
        HostSignIn signIn = service.register("alex", PASSWORD);

        clock.advance(HostAccountService.SESSION_LIFETIME);

        assertThrows(HostAuthenticationException.class, () -> service.authenticate(signIn.token()));
    }

    @Test
    void logoutEndsOnlyThatSignIn() {
        HostSignIn first = service.register("alex", PASSWORD);
        HostSignIn second = service.login("alex", PASSWORD);

        service.logout(first.token());

        assertThrows(HostAuthenticationException.class, () -> service.authenticate(first.token()));
        assertEquals(second.account().getId(), service.authenticate(second.token()).getId());
    }

    @Test
    void tokensAreStoredOnlyAsHashes() {
        HostSignIn signIn = service.register("alex", PASSWORD);

        assertTrue(sessions.byHash.keySet().stream().noneMatch(signIn.token()::equals));
    }

    // ---- fakes ----------------------------------------------------------------------------------

    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) { this.now = now; }
        void advance(Duration duration) { now = now.plus(duration); }
        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    private static final class FakeHasher implements PasswordHasher {
        @Override public PasswordHash hash(String password) { return new PasswordHash("hashed:" + password); }
        @Override public boolean matches(String password, PasswordHash hash) { return hash.value().equals("hashed:" + password); }
    }

    private static final class FakeTokens implements SessionTokenGenerator {
        private final AtomicInteger next = new AtomicInteger();
        @Override public String newToken() { return "token-" + next.incrementAndGet(); }
        @Override public String hash(String token) { return "sha:" + token; }
    }

    private static final class FakeHostAccounts implements HostAccountRepository {
        private final Map<PlayerId, HostAccount> byId = new HashMap<>();

        @Override public HostAccount save(HostAccount account) { byId.put(account.getId(), account); return account; }
        @Override public Optional<HostAccount> findById(PlayerId id) { return Optional.ofNullable(byId.get(id)); }
        @Override public boolean existsById(PlayerId id) { return byId.containsKey(id); }
        @Override public Optional<HostAccount> findByUsername(String username) {
            return byId.values().stream().filter(account -> account.getUsername().equals(username)).findFirst();
        }
    }

    private static final class FakeSessions implements HostSessionRepository {
        private final Map<String, HostSession> byHash = new HashMap<>();

        @Override public HostSession save(HostSession session) { byHash.put(session.getTokenHash(), session); return session; }
        @Override public Optional<HostSession> findByTokenHash(String tokenHash) { return Optional.ofNullable(byHash.get(tokenHash)); }
        @Override public void deleteByTokenHash(String tokenHash) { byHash.remove(tokenHash); }
        @Override public void deleteExpired(PlayerId hostId, Instant now) {
            byHash.values().removeIf(session -> session.getHostId().equals(hostId) && session.isExpiredAt(now));
        }
    }

    private static final class FakeLoginAttempts implements LoginAttemptTracker {
        private final Map<String, Integer> failures = new HashMap<>();
        private final Map<String, Boolean> locked = new HashMap<>();

        int failures(String username) { return failures.getOrDefault(username, 0); }
        void lock(String username) { locked.put(username, true); }
        @Override public boolean isLockedOut(String username) { return locked.getOrDefault(username, false); }
        @Override public void recordFailure(String username) { failures.merge(username, 1, Integer::sum); }
        @Override public void reset(String username) { failures.remove(username); locked.remove(username); }
    }
}
