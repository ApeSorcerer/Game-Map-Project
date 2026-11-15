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

@RestController
@CrossOrigin
@RequestMapping("/api/hosts")
public class HostAuthController {

    private final HostAccountService hostAccountService;

    public HostAuthController(HostAccountService hostAccountService) {
        this.hostAccountService = hostAccountService;
    }

    // POST /api/hosts/register
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public HostSignInResponse register(@RequestBody HostCredentialsRequest request, HttpServletRequest http) {
        return HostSignInResponse.from(
                hostAccountService.register(request.username(), request.password(), http.getRemoteAddr()));
    }

    // POST /api/hosts/login
    @PostMapping("/login")
    public HostSignInResponse login(@RequestBody HostCredentialsRequest request, HttpServletRequest http) {
        return HostSignInResponse.from(
                hostAccountService.login(request.username(), request.password(), http.getRemoteAddr()));
    }

    // POST /api/hosts/logout (Authorization: Bearer ...)
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        hostAccountService.logout(BearerToken.from(authorization));
    }

    // GET /api/hosts/me (Authorization: Bearer ...)
    @GetMapping("/me")
    public HostAccountResponse me(@CurrentHost HostAccount host) {
        return HostAccountResponse.from(host);
    }
}
