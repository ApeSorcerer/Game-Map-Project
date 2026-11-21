package com.softwareProject.game_map.adapters.http;

import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.softwareProject.game_map.application.HostAccountService;
import com.softwareProject.game_map.domain.model.HostAccount;

/** Fills {@link CurrentHost} parameters from the request's bearer token. */
@Component
public class CurrentHostArgumentResolver implements HandlerMethodArgumentResolver {

    private final HostAccountService hostAccounts;

    public CurrentHostArgumentResolver(HostAccountService hostAccounts) {
        this.hostAccounts = hostAccounts;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentHost.class)
                && HostAccount.class.isAssignableFrom(parameter.getParameterType());
    }

    @Override
    public HostAccount resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                       NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        String token = BearerToken.from(webRequest.getHeader(HttpHeaders.AUTHORIZATION));
        if (token == null && !parameter.getParameterAnnotation(CurrentHost.class).required()) return null;
        return hostAccounts.authenticate(token);
    }
}
