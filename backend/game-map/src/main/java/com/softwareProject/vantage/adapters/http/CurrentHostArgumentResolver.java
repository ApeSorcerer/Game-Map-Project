package com.softwareProject.vantage.adapters.http;

import com.softwareProject.vantage.application.exceptions.HostAuthenticationException;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.softwareProject.vantage.application.HostAccountService;
import com.softwareProject.vantage.domain.model.HostAccount;

/** Fills {@link CurrentHost} parameters from the request's bearer token. */
@Component
public class CurrentHostArgumentResolver implements HandlerMethodArgumentResolver {

    private final HostAccountService hostAccounts;

    /**
     * Creates the resolver.
     *
     * @param hostAccounts used to find the host a token belongs to
     */
    public CurrentHostArgumentResolver(HostAccountService hostAccounts) {
        this.hostAccounts = hostAccounts;
    }

    /**
     * Supports parameters annotated with {@link CurrentHost} whose type is {@link HostAccount}.
     *
     * @param parameter the controller method parameter
     * @return {@code true} if this resolver fills the parameter
     */
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentHost.class)
                && HostAccount.class.isAssignableFrom(parameter.getParameterType());
    }

    /**
     * Finds the signed-in host from the request's {@code Authorization} header.
     *
     * @param parameter     the controller method parameter
     * @param mavContainer  not used
     * @param webRequest    the current request
     * @param binderFactory not used
     * @return the signed-in host, or {@code null} if the parameter is optional and no token was sent
     * @throws HostAuthenticationException if a needed token is missing,
     *         or the token sent is unknown or expired
     */
    @Override
    public HostAccount resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                       NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        String token = BearerToken.from(webRequest.getHeader(HttpHeaders.AUTHORIZATION));
        if (token == null && !parameter.getParameterAnnotation(CurrentHost.class).required()) return null;
        return hostAccounts.authenticate(token);
    }
}
