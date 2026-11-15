package com.softwareProject.game_map.application;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.softwareProject.game_map.application.ports.LoginAttemptTracker;
import com.softwareProject.game_map.application.ports.PasswordHasher;
import com.softwareProject.game_map.application.ports.SessionTokenGenerator;
import com.softwareProject.game_map.domain.model.HostAccount;
import com.softwareProject.game_map.domain.model.HostSession;
import com.softwareProject.game_map.domain.model.PasswordHash;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.repository.HostAccountRepository;
import com.softwareProject.game_map.domain.repository.HostSessionRepository;

/**
 * Registers hosts and signs them in with a username and password. A sign-in gives the browser a
 * token, and every host-only request must carry it: knowing a host's username or id is not enough.
 */
@Service
@Transactional
public class HostAccountService {

    static final Duration SESSION_LIFETIME = Duration.ofDays(30);

    // Ids go to the browser as JSON numbers, so they must stay within Number.MAX_SAFE_INTEGER.
    private static final long MAX_SAFE_ID = (1L << 53) - 1;
    private static final SecureRandom secureRandom = new SecureRandom();

    private final HostAccountRepository hostAccounts;
    private final HostSessionRepository sessions;
    private final PasswordHasher passwordHasher;
    private final SessionTokenGenerator tokens;
    private final LoginAttemptTracker loginAttempts;
    private final Clock clock;
    // Checked against when the username doesn't exist, so a wrong username takes as long as a wrong password
    // and response times don't reveal which usernames are registered.
    private final PasswordHash unknownUserHash;

    @Autowired
    public HostAccountService(HostAccountRepository hostAccounts, HostSessionRepository sessions,
                              PasswordHasher passwordHasher, SessionTokenGenerator tokens,
                              LoginAttemptTracker loginAttempts) {
        this(hostAccounts, sessions, passwordHasher, tokens, loginAttempts, Clock.systemUTC());
    }

    HostAccountService(HostAccountRepository hostAccounts, HostSessionRepository sessions,
                       PasswordHasher passwordHasher, SessionTokenGenerator tokens,
                       LoginAttemptTracker loginAttempts, Clock clock) {
        this.hostAccounts = hostAccounts;
        this.sessions = sessions;
        this.passwordHasher = passwordHasher;
        this.tokens = tokens;
        this.loginAttempts = loginAttempts;
        this.clock = clock;
        this.unknownUserHash = passwordHasher.hash(tokens.newToken());
    }

    public HostSignIn register(String username, String password, String client) {
        String throttleKey = "register|" + clientOrUnknown(client);
        if (loginAttempts.isLockedOut(throttleKey)) {
            throw new TooManyLoginAttemptsException();
        }

        String normalized = HostAccount.normalizeUsername(username);
        HostAccount.validateNewPassword(password);
        PasswordHash passwordHash = passwordHasher.hash(password);

        try {
            HostAccount account = hostAccounts.findByUsername(normalized)
                    .map(existing -> claimOrReject(existing, passwordHash))
                    .orElseGet(() -> HostAccount.registered(newHostId(), normalized, passwordHash));

            // save also throws UsernameTakenException if someone registered the same username a moment ago
            return startSession(hostAccounts.save(account));
        } catch (UsernameTakenException taken) {
            loginAttempts.recordFailure(throttleKey);
            throw taken;
        }
    }

    public HostSignIn login(String username, String password, String client) {
        String normalized = HostAccount.normalizeUsername(username);
        String throttleKey = "login|" + normalized + "|" + clientOrUnknown(client);
        if (loginAttempts.isLockedOut(throttleKey)) {
            throw new TooManyLoginAttemptsException();
        }

        Optional<HostAccount> account = hostAccounts.findByUsername(normalized).filter(HostAccount::isClaimed);
        PasswordHash expected = account.flatMap(HostAccount::getPasswordHash).orElse(unknownUserHash);
        boolean passwordMatches = password != null && passwordHasher.matches(password, expected);

        if (account.isEmpty() || !passwordMatches) {
            loginAttempts.recordFailure(throttleKey);
            throw new HostAuthenticationException("Wrong username or password");
        }

        loginAttempts.reset(throttleKey);
        return startSession(account.get());
    }

    /** The host a sign-in token belongs to. */
    @Transactional(readOnly = true)
    public HostAccount authenticate(String token) {
        if (token == null || token.isBlank()) {
            throw new HostAuthenticationException("Sign in as a host first");
        }

        HostSession session = sessions.findByTokenHash(tokens.hash(token))
                .filter(found -> !found.isExpiredAt(clock.instant()))
                .orElseThrow(() -> new HostAuthenticationException("Your sign-in has expired. Sign in again."));

        return hostAccounts.findById(session.getHostId())
                .orElseThrow(() -> new HostAuthenticationException("Sign in as a host first"));
    }

    /** Ends the sign-in on the browser holding this token; other browsers stay signed in. */
    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            sessions.deleteByTokenHash(tokens.hash(token));
        }
    }

    private static String clientOrUnknown(String client) {
        return client == null || client.isBlank() ? "unknown" : client;
    }

    private HostAccount claimOrReject(HostAccount existing, PasswordHash passwordHash) {
        if (existing.isClaimed()) {
            throw new UsernameTakenException();
        }
        return existing.claim(passwordHash);
    }

    private HostSignIn startSession(HostAccount account) {
        Instant now = clock.instant();
        sessions.deleteExpired(account.getId(), now);

        String token = tokens.newToken();
        sessions.save(new HostSession(tokens.hash(token), account.getId(), now.plus(SESSION_LIFETIME)));
        return new HostSignIn(account, token);
    }

    // Random rather than sequential so host ids don't reveal how many hosts there are.
    private PlayerId newHostId() {
        PlayerId id;
        do {
            id = new PlayerId(secureRandom.nextLong(1, MAX_SAFE_ID + 1));
        } while (hostAccounts.existsById(id));
        return id;
    }
}
