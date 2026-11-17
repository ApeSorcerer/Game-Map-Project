package com.softwareProject.game_map.application;

import com.softwareProject.game_map.domain.model.HostAccount;

/** A successful sign-in: the account and the token the browser sends back to act as it. */
public record HostSignIn(HostAccount account, String token) {

    // Keeps the token out of logs.
    @Override
    public String toString() {
        return "HostSignIn[account=" + account.getUsername() + ", token=hidden]";
    }
}
