
package com.softwareProject.game_map.infrastructure.config;

import com.softwareProject.game_map.application.PlayerSessionTokenService;
import com.softwareProject.game_map.application.PlayerSessionTokenService.PlayerIdentity;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class PlayerTokenAuthenticationFilter extends OncePerRequestFilter {

    private final PlayerSessionTokenService tokenService;

    public PlayerTokenAuthenticationFilter(
            PlayerSessionTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String authorization = request.getHeader("Authorization");

        if (authorization != null) {
            if (!authorization.startsWith("Bearer ")) {
                response.sendError(401, "Invalid authorization header");
                return;
            }

            try {
                String token = authorization.substring(7);
                PlayerIdentity identity = tokenService.validateToken(token);

                var authentication =
                        new UsernamePasswordAuthenticationToken(
                                identity,
                                null,
                                List.of()
                        );

                SecurityContextHolder.getContext()
                        .setAuthentication(authentication);

            } catch (IllegalArgumentException e) {
                SecurityContextHolder.clearContext();
                response.sendError(401, "Invalid session token");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
