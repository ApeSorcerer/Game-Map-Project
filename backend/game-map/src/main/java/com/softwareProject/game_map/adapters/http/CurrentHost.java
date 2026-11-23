package com.softwareProject.game_map.adapters.http;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a controller parameter of type {@link com.softwareProject.game_map.domain.model.HostAccount} to be filled
 * with the signed-in host, found from the request's bearer token by {@link CurrentHostArgumentResolver}.
 * <p>
 * Taking a parameter like this is what makes an endpoint need a sign-in; endpoints without one are unaffected.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CurrentHost {
    /**
     * Whether the request must come from a signed-in host. When {@code false}, a request with no token gets
     * {@code null}; a token that is sent must still be valid.
     *
     * @return {@code true} (the default) to reject requests that aren't signed in with 401 Unauthorized
     */
    boolean required() default true;
}
