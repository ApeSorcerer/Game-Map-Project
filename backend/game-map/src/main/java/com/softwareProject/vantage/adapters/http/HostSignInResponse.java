package com.softwareProject.vantage.adapters.http;

import com.softwareProject.vantage.application.HostSignIn;

public record HostSignInResponse(
        String token,
        HostAccountResponse host
) {
    static HostSignInResponse from(HostSignIn signIn) {
        return new HostSignInResponse(signIn.token(), HostAccountResponse.from(signIn.account()));
    }
}
