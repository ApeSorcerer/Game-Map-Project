
package com.softwareProject.game_map.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.http.HttpStatus;
import com.softwareProject.game_map.application.PlayerSessionTokenService;
import jakarta.servlet.DispatcherType;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            PlayerSessionTokenService tokenService
    ) throws Exception {

        return http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> {
                })
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())

                // Return 401 when authentication is missing
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(
                                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)
                        )
                )

                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // New players may create rooms or join with a new ID. Existing IDs are
                        // checked against a matching player token inside RoomController.
                        .requestMatchers(HttpMethod.POST, "/rooms", "/rooms/*/join").permitAll()
                        .requestMatchers(HttpMethod.GET, "/rooms/**", "/", "/index.html", "/room/**", "/assets/**", "/favicon.ico").permitAll()
                        // These host endpoints use the existing @CurrentHost bearer resolver.
                        .requestMatchers("/api/hosts/register", "/api/hosts/login", "/api/hosts/logout", "/api/hosts/me").permitAll()
                        .requestMatchers("/api/presets/defaults", "/api/presets/**").permitAll()
                        // WebSocket player identity is checked by GameWebSocketHandler.
                        .requestMatchers("/game/**").permitAll()
                        // PlayerTokenAuthenticationFilter validates these bearer sessions.
                        .requestMatchers(HttpMethod.PUT, "/rooms/*/settings", "/rooms/*/host").permitAll()
                        .requestMatchers(HttpMethod.POST, "/rooms/*/leave/**").permitAll()
                        .anyRequest().denyAll())
                .addFilterBefore(
                        new PlayerTokenAuthenticationFilter(tokenService),
                        AnonymousAuthenticationFilter.class
                )
                .build();
    }
}
