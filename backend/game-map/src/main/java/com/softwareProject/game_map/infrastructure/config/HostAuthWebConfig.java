package com.softwareProject.game_map.infrastructure.config;

import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.softwareProject.game_map.adapters.http.CurrentHostArgumentResolver;

/**
 * Lets controllers take the signed-in host as a {@code @CurrentHost} parameter. Only endpoints that ask for it
 * need a sign-in; every other endpoint is unaffected.
 */
@Configuration
public class HostAuthWebConfig implements WebMvcConfigurer {

    private final CurrentHostArgumentResolver currentHostResolver;

    /**
     * Creates the configuration.
     *
     * @param currentHostResolver fills {@code @CurrentHost} parameters
     */
    public HostAuthWebConfig(CurrentHostArgumentResolver currentHostResolver) {
        this.currentHostResolver = currentHostResolver;
    }

    /**
     * Registers the resolver for {@code @CurrentHost} parameters.
     *
     * @param resolvers Spring MVC's list of argument resolvers
     */
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(currentHostResolver);
    }
}
