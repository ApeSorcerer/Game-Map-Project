package com.softwareProject.game_map.adapters.http;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;

import com.softwareProject.game_map.application.HostAccountService;
import com.softwareProject.game_map.domain.model.HostAccount;

/**
 * REST endpoints for host accounts under {@code /api/hosts}: registering, signing in and out, and checking who is
 * signed in.
 * <p>
 * Registering or signing in returns a token. The browser sends it back as {@code Authorization: Bearer <token>}
 * on every host-only request.
 */
@RestController
@CrossOrigin
@RequestMapping("/api/hosts")
public class HostAuthController {

    private final HostAccountService hostAccountService;

    /**
     * Creates the controller.
     *
     * @param hostAccountService the host account use cases
     */
    public HostAuthController(HostAccountService hostAccountService) {
        this.hostAccountService = hostAccountService;
    }

    /**
     * {@code POST /api/hosts/register}: creates a host account and signs the host in. Responds 201 Created;
     * 400 Bad Request if the username or password breaks the rules, 409 Conflict if the username is taken, or
     * 429 Too Many Requests after repeated failures from the same address.
     *
     * @param request the username and password
     * @param http    the request, whose remote address is used to throttle repeated attempts
     * @return the sign-in token and the new account
     */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public HostSignInResponse register(@RequestBody HostCredentialsRequest request, HttpServletRequest http) {
        return HostSignInResponse.from(
                hostAccountService.register(request.username(), request.password(), http.getRemoteAddr()));
    }

    /**
     * {@code POST /api/hosts/login}: signs a host in. Responds 401 Unauthorized if the username or password is
     * wrong, or 429 Too Many Requests after repeated failures.
     *
     * @param request the username and password
     * @param http    the request, whose remote address is used to throttle repeated attempts
     * @return the sign-in token and the account
     */
    @PostMapping("/login")
    public HostSignInResponse login(@RequestBody HostCredentialsRequest request, HttpServletRequest http) {
        return HostSignInResponse.from(
                hostAccountService.login(request.username(), request.password(), http.getRemoteAddr()));
    }

    /**
     * {@code POST /api/hosts/logout}: ends the sign-in whose token is in the {@code Authorization} header.
     * Responds 204 No Content, even if no token was sent.
     *
     * @param authorization the {@code Authorization} header, if any
     */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        hostAccountService.logout(BearerToken.from(authorization));
    }

    /**
     * {@code GET /api/hosts/me}: returns the signed-in host, so the browser can check its token is still valid.
     * Responds 401 Unauthorized if it isn't.
     *
     * @param host the signed-in host
     * @return the host's account details
     */
    @GetMapping("/me")
    public HostAccountResponse me(@CurrentHost HostAccount host) {
        return HostAccountResponse.from(host);
    }
}
