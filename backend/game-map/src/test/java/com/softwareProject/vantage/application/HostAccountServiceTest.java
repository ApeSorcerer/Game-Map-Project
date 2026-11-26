package com.softwareProject.vantage.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.softwareProject.vantage.application.exceptions.HostAuthenticationException;
import com.softwareProject.vantage.application.exceptions.TooManyLoginAttemptsException;
import com.softwareProject.vantage.application.exceptions.UsernameTakenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.softwareProject.vantage.adapters.security.InMemoryLoginAttemptTracker;
import com.softwareProject.vantage.application.ports.PasswordHasher;
import com.softwareProject.vantage.application.ports.SessionTokenGenerator;
import com.softwareProject.vantage.domain.model.HostAccount;
import com.softwareProject.vantage.domain.model.HostSession;
import com.softwareProject.vantage.domain.model.PasswordHash;
import com.softwareProject.vantage.domain.model.PlayerId;
import com.softwareProject.vantage.domain.repository.HostAccountRepository;
import com.softwareProject.vantage.domain.repository.HostSessionRepository;

class HostAccountServiceTest {

    private static final String PASSWORD = "correct password";
    private static final String CLIENT = "203.0.113.1";
    private static final String OTHER_CLIENT = "198.51.100.7";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-11-15T12:00:00Z"));
    private final FakeHostAccounts accounts = new FakeHostAccounts();
    private final FakeSessions sessions = new FakeSessions();
    private final InMemoryLoginAttemptTracker loginAttempts = new InMemoryLoginAttemptTracker();
    private final FakeHasher hasher = new FakeHasher();
    private HostAccountService service;

    @BeforeEach
    void setUp() {
        service = new HostAccountService(accounts, sessions, hasher, new FakeTokens(), loginAttempts, clock);
    }

    @Test
    void registerSignsTheNewHostIn() {
        HostSignIn signIn = service.register("Alex ", PASSWORD, CLIENT);

        assertEquals("alex", signIn.account().getUsername());
        assertEquals(signIn.account().getId(), service.authenticate(signIn.token()).getId());
    }

    @Test
    void registerRejectsATakenUsernameWhateverItsCase() {
        service.register("alex", PASSWORD, CLIENT);

        assertThrows(UsernameTakenException.class, () -> service.register("ALEX", "another password", CLIENT));
    }

    @Test
    void registerRejectsAShortPassword() {
        assertThrows(IllegalArgumentException.class, () -> service.register("alex", "short", CLIENT));
    }

    @Test
    void registerClaimsAnAccountFromBeforePasswordsKeepingItsId() {
        PlayerId oldId = new PlayerId(42);
        accounts.save(HostAccount.unclaimed(oldId, "alex"));

        HostSignIn signIn = service.register("alex", PASSWORD, CLIENT);

        assertEquals(oldId, signIn.account().getId());
        assertTrue(signIn.account().isClaimed());
    }

    @Test
    void loginWithTheRightPasswordGivesANewToken() {
        HostSignIn registered = service.register("alex", PASSWORD, CLIENT);

        HostSignIn loggedIn = service.login("Alex", PASSWORD, CLIENT);

        assertEquals(registered.account().getId(), loggedIn.account().getId());
        assertNotEquals(registered.token(), loggedIn.token());
    }

    @Test
    void loginWithTheWrongPasswordFails() {
        service.register("alex", PASSWORD, CLIENT);

        assertThrows(HostAuthenticationException.class, () -> service.login("alex", "wrong password", CLIENT));
    }

    @Test
    void loginToAnUnknownOrUnclaimedUsernameFailsTheSameWay() {
        accounts.save(HostAccount.unclaimed(new PlayerId(42), "old"));

        assertThrows(HostAuthenticationException.class, () -> service.login("nobody", PASSWORD, CLIENT));
        assertThrows(HostAuthenticationException.class, () -> service.login("old", PASSWORD, CLIENT));
    }

    @Test
    void tooManyWrongPasswordsLockOutThatClientEvenWithTheRightPassword() {
        service.register("alex", PASSWORD, CLIENT);
        guessWrongUntilLockedOut("alex", CLIENT);

        assertThrows(TooManyLoginAttemptsException.class, () -> service.login("alex", PASSWORD, CLIENT));
    }

    @Test
    void someoneGuessingCannotLockTheRealHostOut() {
        service.register("alex", PASSWORD, CLIENT);
        guessWrongUntilLockedOut("alex", OTHER_CLIENT);

        assertEquals("alex", service.login("alex", PASSWORD, CLIENT).account().getUsername());
    }

    @Test
    void registeringTakenUsernamesOverAndOverIsSlowedDownForThatClientOnly() {
        service.register("taken", PASSWORD, CLIENT);
        for (int i = 0; i < TRACKER_MAX_FAILURES; i++) {
            assertThrows(UsernameTakenException.class, () -> service.register("taken", PASSWORD, OTHER_CLIENT));
        }

        assertThrows(TooManyLoginAttemptsException.class, () -> service.register("fresh", PASSWORD, OTHER_CLIENT));
        assertEquals("fresh", service.register("fresh", PASSWORD, CLIENT).account().getUsername());
    }

    @Test
    void aUsernameRegisteredBySomeoneElseAtTheSameMomentIsReportedAsTaken() {
        accounts.rejectNextSaveAsTaken = true;

        assertThrows(UsernameTakenException.class, () -> service.register("alex", PASSWORD, CLIENT));
        assertTrue(sessions.byHash.isEmpty(), "no sign-in is started for the failed registration");
    }

    @Test
    void knowingTheHostIdIsNotEnough() {
        HostSignIn signIn = service.register("alex", PASSWORD, CLIENT);

        assertThrows(HostAuthenticationException.class,
                () -> service.authenticate(String.valueOf(signIn.account().getId().value())));
        assertThrows(HostAuthenticationException.class, () -> service.authenticate(null));
    }

    @Test
    void tokensStopWorkingWhenTheyExpire() {
        HostSignIn signIn = service.register("alex", PASSWORD, CLIENT);

        clock.advance(HostAccountService.SESSION_LIFETIME);

        assertThrows(HostAuthenticationException.class, () -> service.authenticate(signIn.token()));
    }

    @Test
    void logoutEndsOnlyThatSignIn() {
        HostSignIn first = service.register("alex", PASSWORD, CLIENT);
        HostSignIn second = service.login("alex", PASSWORD, CLIENT);

        service.logout(first.token());

        assertThrows(HostAuthenticationException.class, () -> service.authenticate(first.token()));
        assertEquals(second.account().getId(), service.authenticate(second.token()).getId());
    }

    @Test
    void tokensAreStoredOnlyAsHashes() {
        HostSignIn signIn = service.register("alex", PASSWORD, CLIENT);

        assertTrue(sessions.byHash.keySet().stream().noneMatch(signIn.token()::equals));
    }

    @Test
    void aSuccessfulLoginClearsEarlierFailures() {
        service.register("alex", PASSWORD, CLIENT);
        for (int i = 0; i < TRACKER_MAX_FAILURES - 1; i++) {
            assertThrows(HostAuthenticationException.class, () -> service.login("alex", "wrong password", CLIENT));
        }
        service.login("alex", PASSWORD, CLIENT);

        for (int i = 0; i < TRACKER_MAX_FAILURES - 1; i++) {
            assertThrows(HostAuthenticationException.class, () -> service.login("alex", "wrong password", CLIENT));
        }
        assertEquals("alex", service.login("alex", PASSWORD, CLIENT).account().getUsername());
    }

    @Test
    void anUnknownUsernameStillHasAPasswordCheckedSoTimingRevealsNothing() {
        hasher.matchesCalls = 0;

        assertThrows(HostAuthenticationException.class, () -> service.login("nobody", PASSWORD, CLIENT));

        assertEquals(1, hasher.matchesCalls);
    }

    @Test
    void signingInClearsAwayTheHostsExpiredSessions() {
        HostSignIn old = service.register("alex", PASSWORD, CLIENT);
        clock.advance(HostAccountService.SESSION_LIFETIME.plusSeconds(1));

        HostSignIn fresh = service.login("alex", PASSWORD, CLIENT);

        assertEquals(1, sessions.byHash.size());
        assertTrue(sessions.byHash.containsKey("sha:" + fresh.token()));
        assertThrows(HostAuthenticationException.class, () -> service.authenticate(old.token()));
    }

    private static final int TRACKER_MAX_FAILURES = 5;

    private void guessWrongUntilLockedOut(String username, String client) {
        for (int i = 0; i < TRACKER_MAX_FAILURES; i++) {
            assertThrows(HostAuthenticationException.class, () -> service.login(username, "wrong password", client));
        }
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
        int matchesCalls;

        @Override public PasswordHash hash(String password) { return new PasswordHash("hashed:" + password); }
        @Override public boolean matches(String password, PasswordHash hash) {
            matchesCalls++;
            return hash.value().equals("hashed:" + password);
        }
    }

    private static final class FakeTokens implements SessionTokenGenerator {
        private final AtomicInteger next = new AtomicInteger();
        @Override public String newToken() { return "token-" + next.incrementAndGet(); }
        @Override public String hash(String token) { return "sha:" + token; }
    }

    private static final class FakeHostAccounts implements HostAccountRepository {
        private final Map<PlayerId, HostAccount> byId = new HashMap<>();
        // stands in for another request saving the same username first
        boolean rejectNextSaveAsTaken;

        @Override public HostAccount save(HostAccount account) {
            if (rejectNextSaveAsTaken) {
                rejectNextSaveAsTaken = false;
                throw new UsernameTakenException();
            }
            byId.put(account.getId(), account);
            return account;
        }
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
}
