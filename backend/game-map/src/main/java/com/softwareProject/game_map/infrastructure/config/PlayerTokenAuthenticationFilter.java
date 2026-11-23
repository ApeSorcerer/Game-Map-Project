
package com.softwareProject.game_map.infrastructure.config;

import com.softwareProject.game_map.application.PlayerSessionTokenService;
import com.softwareProject.game_map.application.PlayerSessionTokenService.PlayerIdentity;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

public class PlayerTokenAuthenticationFilter extends OncePerRequestFilter {

    private final PlayerSessionTokenService tokenService;

    public PlayerTokenAuthenticationFilter(
            PlayerSessionTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return !(path.matches("/rooms/[^/]+/(settings|host)") || path.matches("/rooms/[^/]+/leave/[^/]+"));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            response.sendError(401, "Player session required");
            return;
        }

        try {
            PlayerIdentity identity = tokenService.validateToken(authorization.substring(7));
            var authentication = new UsernamePasswordAuthenticationToken(identity, null, List.of());
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (IllegalArgumentException e) {
            SecurityContextHolder.clearContext();
            response.sendError(401, "Invalid session token");
            return;
        }

        filterChain.doFilter(request, response);
    }
}
