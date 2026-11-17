package com.softwareProject.game_map.adapters.http;

import com.softwareProject.game_map.application.HostSignIn;

public record HostSignInResponse(
        String token,
        HostAccountResponse host
) {
    static HostSignInResponse from(HostSignIn signIn) {
        return new HostSignInResponse(signIn.token(), HostAccountResponse.from(signIn.account()));
    }
}
