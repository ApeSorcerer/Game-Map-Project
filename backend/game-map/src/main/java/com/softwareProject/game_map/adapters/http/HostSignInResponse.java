package com.softwareProject.game_map.adapters.http;

import com.softwareProject.game_map.application.HostSignIn;

/**
 * The response to a successful registration or sign-in.
 *
 * @param token the sign-in token, to send back as {@code Authorization: Bearer <token>}
 * @param host  the signed-in host's account
 */
public record HostSignInResponse(
        String token,
        HostAccountResponse host
) {
    /**
     * Builds the response for a sign-in.
     *
     * @param signIn the successful sign-in
     * @return the token and the account's public details
     */
    static HostSignInResponse from(HostSignIn signIn) {
        return new HostSignInResponse(signIn.token(), HostAccountResponse.from(signIn.account()));
    }
}
